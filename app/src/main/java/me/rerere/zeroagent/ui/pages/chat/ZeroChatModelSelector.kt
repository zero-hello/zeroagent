package me.rerere.zeroagent.ui.pages.chat

import androidx.compose.foundation.layout.*
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    GlasmioMenu(
        expanded = open, onExpandedChange = { open = it },
        itemCount = (groups.values.sumOf { it.size } + groups.size).coerceAtLeast(1),
        backdrop = rememberCanvasBackdrop(ZeroTheme.colors.surfaceElevated),
        keepAnchorVisible = true, morphFromAnchor = false, exportChildBackdrop = false,
        forceBelowAnchor = true, centerHorizontally = true,
        anchor = { toggle ->
            ZeroCapsuleButton(onClick = toggle, modifier = Modifier.widthIn(max = 330.dp)) {
                if (model != null) ZeroStatusDot(animated = warming)
                Text(model?.let { chatModelLabel(it, providers) } ?: stringResource(R.string.model_list_select_model),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
            }
        },
    ) { _, close ->
        if (groups.isEmpty()) {
            GlasmioMenuItem(title = stringResource(R.string.model_list_select_model), enabled = false, onClick = {})
        }
        listOf(false, true).forEach { local ->
            val entries = groups[local].orEmpty()
            if (entries.isNotEmpty()) {
                GlasmioMenuItem(
                    title = stringResource(if (local) R.string.zero_v6_model_local else R.string.zero_v6_model_cloud),
                    enabled = false, onClick = {},
                )
                entries.forEach { (provider, candidate) ->
                    key(provider.id, candidate.id) {
                        GlasmioMenuItem(
                            title = candidate.displayName.ifBlank { candidate.modelId }, subtitle = provider.name,
                            checked = model?.id == candidate.id,
                            onClick = { onSelect(candidate); feedback(ZeroFeedbackEvent.Select); close() },
                        )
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