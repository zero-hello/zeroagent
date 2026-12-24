package me.rerere.zeroagent.ui.pages.chat

import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioListRow

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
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
import me.rerere.zeroagent.ui.components.ui.ZeroAgentAlertDialog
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
    GlasmioButton(size = GlasmioButtonSize.Small, onClick = { open = true }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_backup_models, model.generation.fallbackModelIds.size)) }
    if (!open) return
    val candidates = remember(model, settings.providers) { fallbackCandidates(model, settings) }
    var selected by remember(model.id) { mutableStateOf(model.generation.fallbackModelIds) }
    ZeroAgentAlertDialog(
        onDismissRequest = { open = false },
        title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_a_backup_model)) },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_zeroagent_will_show_your_choices_if_the))
                if (candidates.isEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_no_other_chat_models_are_enabled))
                candidates.forEach { item ->
                    val id = item.model.id.toString()
                    GlasmioListRow(showTopSeparator = false, showDisclosure = false,
                        titleContent = { Text(item.model.displayName.ifBlank { item.model.modelId }) },
                        subtitleContent = { Text(item.provider.name) },
                        trailing = { Checkbox(checked = id in selected, onCheckedChange = {
                            selected = if (it) selected + id else selected - id
                        }) },
                    )
                }
            }
        },
        confirmButton = { GlasmioButton(size = GlasmioButtonSize.Small, onClick = { onUpdate(selected.intersect(candidates.map { it.model.id.toString() }.toSet())); open = false }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_save)) } },
        dismissButton = { GlasmioButton(size = GlasmioButtonSize.Small, onClick = { open = false }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } },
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
    GlasmioButton(size = GlasmioButtonSize.Small, onClick = { open = true }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_backup_models_37)) }
    if (open) ZeroAgentAlertDialog(
        onDismissRequest = { open = false },
        title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_switch_backup_model)) },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                candidates.forEach { item ->
                    GlasmioButton(size = GlasmioButtonSize.Small, onClick = { open = false; selection = item }) {
                        Text("${item.model.displayName.ifBlank { item.model.modelId }} · ${item.provider.name}")
                    }
                }
            }
        },
        confirmButton = { GlasmioButton(size = GlasmioButtonSize.Small, onClick = { open = false }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } },
    )
    selection?.let { item ->
        ZeroAgentAlertDialog(
            onDismissRequest = { selection = null },
            title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_switch_to, item.provider.name)) },
            text = {
                val data = if (hasAttachments) "對話、適用的背景資料和附件" else "對話和適用的背景資料"
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_when_you_continue_will_be_sent_to, data, item.provider.name))
            },
            confirmButton = { GlasmioButton(size = GlasmioButtonSize.Small, onClick = { selection = null; onSwitch(item.model, true) }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_switch_and_continue)) } },
            dismissButton = {
                androidx.compose.foundation.layout.Row {
                    GlasmioButton(size = GlasmioButtonSize.Small, onClick = { selection = null }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) }
                    GlasmioButton(size = GlasmioButtonSize.Small, onClick = { selection = null; onSwitch(item.model, false) }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_switch_only)) }
                }
            },
        )
    }
}