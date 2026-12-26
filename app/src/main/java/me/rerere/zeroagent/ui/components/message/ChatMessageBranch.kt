package me.rerere.zeroagent.ui.components.message
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.produceState
import me.rerere.zeroagent.ui.mochi.ActionDialog
import me.rerere.zeroagent.utils.generateUnifiedDiff
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import ui.feice.mochi.basic.MochiIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.model.MessageNode

@Composable
fun ChatMessageBranchSelector(
    node: MessageNode,
    modifier: Modifier = Modifier,
    onUpdate: (MessageNode) -> Unit,
) {
    if (node.messages.size <= 1) return
    val currentIndex = node.selectIndex.takeIf { it in node.messages.indices } ?: node.messages.lastIndex
    var compare by remember(node.id, currentIndex) { mutableStateOf(false) }
    val comparisonIndex = if (currentIndex > 0) currentIndex - 1 else 1
    if (compare) {
        val previous = minOf(currentIndex, comparisonIndex)
        val next = maxOf(currentIndex, comparisonIndex)
        val old = node.messages[previous]
        val new = node.messages[next]
        val diff by produceState<List<String>?>(null, old, new) {
            value = withContext(Dispatchers.Default) {
                val before = old.toText()
                val after = new.toText()
                if (before == after) emptyList()
                else if (before.length + after.length > 48_000 ||
                    (before.count { it == '\n' } + 1L) * (after.count { it == '\n' } + 1L) > 1_000_000L
                ) listOf("內容太長，請分別查看兩個版本。")
                else generateUnifiedDiff(before, after, "reply", 2).orEmpty().lineSequence()
                    .drop(2).toList()
            }
        }
        ActionDialog(
            onDismissRequest = { compare = false },
            title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_version, previous + 1, next + 1)) },
            text = {
                when {
                    diff == null -> Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_comparing))
                    diff.isNullOrEmpty() -> Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_the_two_versions_are_the_same))
                    else -> Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())) {
                        diff.orEmpty().forEach { line ->
                            Text(
                                text = line,
                                fontFamily = FontFamily.Monospace,
                                color = when {
                                    line.startsWith("+") -> MaterialTheme.colorScheme.primary
                                    line.startsWith("-") -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = { MochiButton(
                onClick = { compare = false },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_close)) } },
        )
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        IconButton(
            onClick = { onUpdate(node.copy(selectIndex = currentIndex - 1)) },
            enabled = currentIndex > 0,
        ) {
            Icon(ZeroIcons.Back, stringResource(R.string.accessibility_previous_branch), Modifier.size(18.dp))
        }
        Text(
            text = stringResource(R.string.chat_branch_position, currentIndex + 1, node.messages.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        IconButton(
            onClick = { onUpdate(node.copy(selectIndex = currentIndex + 1)) },
            enabled = currentIndex < node.messages.lastIndex,
        ) {
            Icon(ZeroIcons.Next, stringResource(R.string.accessibility_next_branch), Modifier.size(18.dp))
        }
        MochiButton(
            onClick = { compare = true },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_compare_395)) }
    }
}
