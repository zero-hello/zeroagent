package me.rerere.zeroagent.ui.components.message

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.ArrowDown01
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.usage.TurnFooter
import me.rerere.zeroagent.data.usage.UsageCallView
import me.rerere.zeroagent.data.usage.UsagePurpose
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.motion.MotionVisibility
import me.rerere.zeroagent.ui.theme.JetbrainsMono
import me.rerere.zeroagent.utils.formatNumber
import me.rerere.zeroagent.utils.toFixed
import kotlin.math.roundToInt

/**
 * P2-12b / D6 — the turn view, the single footer under an assistant reply.
 *
 * Collapsed it is one summary line (`N calls` + totals + the turn's elapsed time); tapping it
 * expands the per-call list. Two things are live (D6):
 *
 *  - `usage` comes from [TurnFooter] and is re-read while the turn runs, so a call that has just
 *    completed shows up without waiting for the tool loop to end;
 *  - the elapsed counter ticks once a second while [TurnFooter.running], then freezes on the
 *    turn's finished value.
 *
 * When the ledger has no row for a still-running turn, `usage` is null and the line shows
 * “counting…” instead of an empty or stale summary.
 */
@Composable
internal fun TurnUsageLine(
    footer: TurnFooter,
    modifier: Modifier = Modifier,
) {
    val usage = footer.usage
    val colors = ZeroTheme.colors
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier.padding(horizontal = 4.dp)) {
        if (usage == null) {
            Text(stringResource(R.string.chat_message_turn_pending), color = colors.textSecondary,
                style = MaterialTheme.typography.labelSmall)
            return@Column
        }
        val summary = buildString {
            append((usage.inputTokens + usage.outputTokens).tokensText())
            usage.tokensPerSecond?.let { append(" · ${it.roundToInt()} tok/s") }
        }
        val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "Usage disclosure")
        val actionLabel = stringResource(if (expanded) R.string.chat_message_turn_collapse else R.string.chat_message_turn_expand)
        Box(
            Modifier.heightIn(min = 48.dp).clickable(
                role = Role.Button,
                onClickLabel = actionLabel,
                onClick = { expanded = !expanded },
            ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                Modifier.border(1.dp, colors.borderSubtle, CircleShape)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(summary, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontFamily = JetbrainsMono, fontFeatureSettings = "tnum"))
                Icon(HugeIcons.ArrowDown01, null, Modifier.size(12.dp).rotate(rotation), tint = colors.textSecondary)
            }
        }
        MotionVisibility(visible = expanded) {
            Column(
                Modifier.widthIn(max = 360.dp).fillMaxWidth()
                    .background(colors.surface, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                UsageMetric(stringResource(R.string.stats_page_ledger_summary_calls), usage.callCount.toString())
                UsageMetric(stringResource(R.string.accessibility_input_tokens), usage.inputTokens.tokensText())
                UsageMetric(stringResource(R.string.accessibility_output_tokens), usage.outputTokens.tokensText())
                if (usage.cacheReported && usage.cachePromptTokens > 0) {
                    val hit = usage.cacheHitTokens.coerceAtMost(usage.cachePromptTokens)
                    val miss = usage.cachePromptTokens - hit
                    val rate = hit * 100 / usage.cachePromptTokens
                    UsageMetric(stringResource(R.string.stats_page_cached_tokens), "${hit.tokensText()} / ${miss.tokensText()}")
                    UsageMetric(stringResource(R.string.stats_page_cache_hit_rate), "$rate%")
                }
                usage.tokensPerSecond?.let {
                    UsageMetric(stringResource(R.string.chat_message_turn_speed), "${it.roundToInt()} tok/s")
                }
                turnCostText(usage.providerCostUsd, usage.costMicros)?.let {
                    UsageMetric(stringResource(R.string.accessibility_cost), it)
                }
                TurnElapsedItem(footer)
                usage.calls.forEach { UsageCallSection(it) }
            }
        }
    }
}

@Composable
private fun UsageMetric(label: String, value: String) {
    val colors = ZeroTheme.colors
    val style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = colors.textSecondary, style = style)
        Text(value, color = colors.textPrimary, maxLines = 1, softWrap = false,
            overflow = TextOverflow.Ellipsis, style = style.copy(fontFamily = JetbrainsMono, fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun TurnElapsedItem(footer: TurnFooter) {
    val nowMs = rememberTickingNowMs(enabled = footer.running)
    val endMs = footer.finishedAtMs ?: nowMs.takeIf { footer.running } ?: return
    UsageMetric(stringResource(R.string.chat_message_turn_elapsed), formatElapsed((endMs - footer.startedAtMs).coerceAtLeast(0)))
}

@Composable
private fun rememberTickingNowMs(enabled: Boolean): Long {
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    return nowMs
}

/** `12.4s` under a minute, `1m 05s` above — a long tool-loop turn stays readable. */
private fun formatElapsed(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    return if (minutes <= 0L) {
        (ms / 1000.0).toFixed(1) + "s"
    } else {
        val seconds = totalSeconds % 60
        "${minutes}m ${seconds.toString().padStart(2, '0')}s"
    }
}

@Composable
private fun UsageCallSection(call: UsageCallView) {
    Text(stringResource(usagePurposeLabel(call.purpose)), Modifier.padding(top = 8.dp),
        color = ZeroTheme.colors.textPrimary, style = MaterialTheme.typography.labelMedium)
    UsageMetric(stringResource(R.string.accessibility_input_tokens), call.inputTokens.formatNumber())
    UsageMetric(stringResource(R.string.accessibility_output_tokens), call.outputTokens.formatNumber())
    if (call.cachedTokensReported && call.cachedTokens > 0) {
        UsageMetric(stringResource(R.string.stats_page_cached_tokens), call.cachedTokens.formatNumber())
    }
    call.latencyMs?.let { ms ->
        UsageMetric(stringResource(R.string.chat_message_turn_elapsed), formatElapsed(ms))
        if (ms > 0) UsageMetric(stringResource(R.string.chat_message_turn_speed),
            "${(call.outputTokens * 1000.0 / ms).roundToInt()} tok/s")
    }
}

/**
 * `~` marks a cost the local price table computed; a provider-reported cost is shown bare.
 * Unpriced calls render nothing rather than "$0" (P2-11: a missing price is not free).
 */
private fun turnCostText(providerCostUsd: Double?, costMicros: Long?): String? {
    if (providerCostUsd != null && providerCostUsd > 0.0) return formatCost(providerCostUsd)
    if (costMicros != null && costMicros > 0L) return "~" + formatCost(costMicros / 1_000_000.0)
    return null
}

private fun usagePurposeLabel(purpose: String): Int = when (purpose) {
    UsagePurpose.MAIN.name -> R.string.chat_message_usage_purpose_main
    UsagePurpose.TOOL_LOOP.name -> R.string.chat_message_usage_purpose_tool_loop
    UsagePurpose.COMPACTION.name -> R.string.chat_message_usage_purpose_compaction
    UsagePurpose.MEMORY_EXTRACT.name -> R.string.chat_message_usage_purpose_memory_extract
    UsagePurpose.SUBAGENT.name -> R.string.chat_message_usage_purpose_subagent
    UsagePurpose.CRON.name -> R.string.chat_message_usage_purpose_cron
    UsagePurpose.WORKFLOW.name -> R.string.chat_message_usage_purpose_workflow
    UsagePurpose.SKILL_TEST.name -> R.string.chat_message_usage_purpose_skill_test
    UsagePurpose.TRANSLATION.name -> R.string.chat_message_usage_purpose_translation
    else -> R.string.chat_message_usage_purpose_unknown
}

/** `formatNumber()` is Int-only; turn totals are Long, so clamp before formatting. */
private fun Long.tokensText(): String =
    if (this in 0..Int.MAX_VALUE.toLong()) toInt().formatNumber() else toString()
