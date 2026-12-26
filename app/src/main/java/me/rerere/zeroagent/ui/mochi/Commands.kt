package me.rerere.zeroagent.ui.mochi

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.LocalContentColor
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.list.MochiListRow
import kotlinx.collections.immutable.toImmutableList

@Composable
fun <T> ChoiceSegments(
    items: List<Pair<T, String>>, selected: T?, onSelected: (T) -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
) {
    if (items.isEmpty()) return
    val labels = remember(items) { items.map { it.second }.toImmutableList() }
    val index = items.indexOfFirst { it.first == selected }
    MochiSegmentedControl(selectedIndex = index.coerceAtLeast(0), items = labels, enabled = enabled,
        modifier = modifier, onSelect = { i -> items.getOrNull(i)?.let { onSelected(it.first) } })
}

/** Rich titles (badges, links or multiple styles) cannot be flattened to a String. */
@Composable
fun RichListRow(
    titleContent: @Composable () -> Unit, modifier: Modifier = Modifier,
    subtitleContent: (@Composable () -> Unit)? = null, leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null,
) {
    val row = if (onClick == null) modifier else modifier.clickable(onClick = onClick)
    Row(row.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            ProvideTextStyle(MochiTheme.textStyles.body, titleContent)
            if (subtitleContent != null) CompositionLocalProvider(LocalContentColor provides MochiTheme.colorScheme.onSurfaceVariant) {
                ProvideTextStyle(MochiTheme.textStyles.bodySmall, subtitleContent)
            }
        }
        trailing?.invoke()
    }
}
