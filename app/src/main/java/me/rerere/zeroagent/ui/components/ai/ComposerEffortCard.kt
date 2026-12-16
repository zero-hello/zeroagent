package me.rerere.zeroagent.ui.components.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.rerere.ai.core.ReasoningCapabilities
import me.rerere.ai.core.ReasoningLevel
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.data.datastore.findProvider
import me.rerere.zeroagent.ui.designsystem.ZeroFeedbackEvent
import me.rerere.zeroagent.ui.designsystem.rememberZeroFeedback
import kotlin.math.roundToInt

internal fun ReasoningLevel.effortName() = when (this) {
    ReasoningLevel.OFF -> "無"
    ReasoningLevel.AUTO -> "自動"
    ReasoningLevel.MINIMAL -> "極低"
    ReasoningLevel.LOW -> "低"
    ReasoningLevel.MEDIUM -> "中"
    ReasoningLevel.HIGH -> "高"
    ReasoningLevel.XHIGH -> "極高"
    ReasoningLevel.MAX -> "最高"
    ReasoningLevel.ULTRA -> "超限"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ComposerEffortCard(
    model: Model?, providers: List<ProviderSetting>, onChooseModel: () -> Unit, onCommit: (ReasoningLevel) -> Unit,
) {
    val revision by ReasoningCapabilities.revision.collectAsState()
    val available = remember(model, providers, revision) {
        ReasoningCapabilities.selectable(model, model?.findProvider(providers))
    }
    val selected = model?.generation?.reasoningLevel
    var preview by remember(model?.id, available, selected) { mutableStateOf<ReasoningLevel?>(null) }
    val level = if (available.isEmpty()) ReasoningLevel.OFF else preview ?: selected?.takeIf { it in available } ?: ReasoningLevel.AUTO
    // Keep tick spacing fixed across commits. The default is selected in model settings,
    // so the slider exposes only the chosen levels. A binary model needs AUTO for “on”.
    val positions = if (available.size == 1) listOf(ReasoningLevel.AUTO) + available else available
    val index = positions.indexOf(level).coerceAtLeast(0)
    val feedback = rememberZeroFeedback()
    val enabled = available.isNotEmpty()
    val high = if (MaterialTheme.colorScheme.surface.luminance() < .45f) Color(0xFFC69AFF) else Color(0xFF6733CA)
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = .52f)
    Column(Modifier.fillMaxWidth().height(132.dp).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(level.effortName(), color = if (enabled) high else muted, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge, maxLines = 1)
        Row(Modifier.height(44.dp).fillMaxWidth().clickable(interactionSource = null, indication = null, onClick = onChooseModel)
            .testTag("composer_pick_model"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text(model?.let { it.displayName.ifBlank { it.modelId } } ?: "選擇模型", Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("  ›", style = MaterialTheme.typography.titleMedium)
        }
        Slider(value = index.toFloat(), onValueChange = { raw ->
            positions.getOrNull(raw.roundToInt())?.takeIf { it != level }?.let {
                preview = it
                feedback(ZeroFeedbackEvent.Select)
            }
        }, onValueChangeFinished = { preview?.let(onCommit) },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("composer_effort")
                .semantics { stateDescription = level.effortName() },
            enabled = enabled && positions.size > 1,
            valueRange = 0f..positions.lastIndex.coerceAtLeast(1).toFloat(), steps = (positions.size - 2).coerceAtLeast(0),
            thumb = {
                Box(Modifier.size(24.dp).shadow(2.dp, CircleShape).background(if (enabled) Color(0xFFFCFCFF) else muted, CircleShape))
            }, track = {
                Box(Modifier.fillMaxWidth().height(12.dp).background(muted.copy(alpha = .2f), CircleShape)) {
                    if (enabled && positions.size > 1 && index > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(index.toFloat() / positions.lastIndex)
                        .background(Brush.horizontalGradient(listOf(Color(0xFF2881FF), Color(0xFFA258FF))), CircleShape))
                }
            })
    }
}
