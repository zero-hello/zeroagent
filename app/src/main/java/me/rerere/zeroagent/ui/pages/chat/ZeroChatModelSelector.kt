package me.rerere.zeroagent.ui.pages.chat

import me.rerere.zeroagent.ui.components.ui.GlassDropdown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.ai.matchesPickerType
import me.rerere.zeroagent.ui.designsystem.*

@Composable
internal fun ZeroChatModelSelector(model: Model?, providers: List<ProviderSetting>, warming: Boolean = false, onSelect: (Model) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val feedback = rememberZeroFeedback()
    val groups = remember(providers) {
        providers.asSequence().filter { it.enabled }.flatMap { provider ->
            provider.models.asSequence().filter { it.matchesPickerType(ModelType.CHAT) }.map { provider to it }
        }.groupBy { (provider, _) -> provider is ProviderSetting.LlamaCppLocal || provider is ProviderSetting.LiteRtLocal }
    }
    Box {
        ZeroCapsuleButton(onClick = {
            open = true
        }, modifier = Modifier.widthIn(max = 330.dp)) {
            if (model != null) ZeroStatusDot(animated = warming)
            Text(model?.let { chatModelLabel(it, providers) } ?: stringResource(R.string.model_list_select_model),
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
        }
        GlassDropdown(open, { open = false }, modifier = Modifier.width(320.dp), fillPanel = true, scrollPanel = false) {
            val colors = ZeroTheme.colors
            LazyColumn(Modifier.heightIn(max = 360.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                if (groups.isEmpty()) item {
                    Text(stringResource(R.string.model_list_select_model), Modifier.padding(16.dp),
                        color = colors.textSecondary)
                }
                listOf(false, true).forEach { local ->
                    val models = groups[local].orEmpty()
                    if (models.isNotEmpty()) {
                        item {
                            Text(stringResource(if (local) R.string.zero_v6_model_local else R.string.zero_v6_model_cloud),
                                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                        items(models, key = { (provider, candidate) -> "${provider.id}/${candidate.id}" }) { (provider, candidate) ->
                            DropdownMenuItem(text = {
                                Column {
                                    Text(candidate.displayName.ifBlank { candidate.modelId }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(provider.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                            }, trailingIcon = if (model?.id == candidate.id) ({ ZeroStatusDot() }) else null,
                                onClick = { onSelect(candidate); feedback(ZeroFeedbackEvent.Select); open = false })
                        }
                    }
                }
            }
        }
    }
}

internal fun chatModelLabel(model: Model, providers: List<ProviderSetting>): String {
    val provider = providers.firstOrNull { provider -> provider.models.any { it.id == model.id } }
    val name = model.displayName.ifBlank { model.modelId }
    return provider?.name?.takeIf { it.isNotBlank() }?.let { "$it: $name" } ?: name
}