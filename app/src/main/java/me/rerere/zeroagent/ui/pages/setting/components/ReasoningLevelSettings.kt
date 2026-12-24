package me.rerere.zeroagent.ui.pages.setting.components

import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import me.rerere.zeroagent.ui.components.ui.ZeroAgentAlertDialog as AlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.rerere.ai.core.ReasoningCapabilities
import me.rerere.ai.core.ReasoningLevel
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelAbility
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.ui.components.ai.effortName
import me.rerere.zeroagent.ui.components.ui.SelectTextField

@Composable
internal fun ReasoningLevelSettings(model: Model, provider: ProviderSetting?, onChange: (Model) -> Unit) {
    val levels = ReasoningCapabilities.selectable(model, provider)
    val generation = model.generation
    val default = generation.reasoningLevel.takeIf { it in levels } ?: ReasoningLevel.AUTO
    var choosing by remember(model.id) { mutableStateOf(false) }
    GlasmioButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_reasoning_effort), style = MaterialTheme.typography.labelLarge)
            Text(levels.joinToString("、") { it.effortName() }.ifBlank { "未設定" },
                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select))
    }
    SelectTextField(value = default.effortName(), options = listOf(ReasoningLevel.AUTO) + levels,
        onOptionSelected = { onChange(model.copy(generation = generation.copy(reasoningLevel = it))) },
        optionToString = { it.effortName() }, readOnly = true,
        label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_default_level)) }, modifier = Modifier.fillMaxWidth())
    if (!choosing) return
    var query by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf(levels.toSet()) }
    AlertDialog(onDismissRequest = { choosing = false }, title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_reasoning_effort)) }, text = {
        Column {
            OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_search_reasoning_levels)) }, modifier = Modifier.fillMaxWidth())
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                val matches = ReasoningLevel.entries.filter { it != ReasoningLevel.AUTO &&
                    (query.trim() in it.effortName() || it.effort.contains(query.trim(), ignoreCase = true)) }
                if (matches.isEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_no_matching_levels), Modifier.padding(vertical = 16.dp))
                matches.forEach { level ->
                    val checked = level in draft
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(checked, role = Role.Checkbox) { draft = if (it) draft + level else draft - level },
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(level.effortName(), Modifier.weight(1f))
                        Checkbox(checked, onCheckedChange = null)
                    }
                }
            }
        }
    }, dismissButton = { GlasmioButton(size = GlasmioButtonSize.Small, onClick = { choosing = false }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } }, confirmButton = {
        GlasmioButton(size = GlasmioButtonSize.Small, onClick = {
            val abilities = if (draft.isEmpty()) model.abilities - ModelAbility.REASONING
                else (model.abilities + ModelAbility.REASONING).distinct()
            onChange(model.copy(abilities = abilities, generation = generation.copy(
                enabledReasoningLevels = draft,
                reasoningLevel = default.takeIf { it in draft } ?: ReasoningLevel.AUTO,
            )))
            choosing = false
        }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_done)) }
    })
}
