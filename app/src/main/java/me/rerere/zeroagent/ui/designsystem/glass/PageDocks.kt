package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.neoruaa.glasmio.ui.GlasmioBottomToolbar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic

// The last destination occupies the merged trailing slot. Only the home dock has a detached search action.
@Composable
internal fun PageDock(selected: Int, onSelect: (Int) -> Unit, vararg labels: Pair<String, ImageVector>) {
    val items = labels.mapIndexed { index, (label, icon) -> GlasmioTabItem(index, label, SfSymbol.House, vector = icon) }
    val view = LocalView.current
    val source = LocalZeroGlassBackdrop.current
    val expanded = remember { mutableFloatStateOf(0f) }
    DockSlot(Modifier) {
        if (source != null && LocalZeroGlassSettings.current.enabled) {
            GlasmioNavigationBarWithTrailingItem(
                items = items.dropLast(1), trailingItem = items.last(), detachTrailingItem = false,
                selectedKey = selected, onSelected = { view.zeroHaptic(ZeroHaptic.SelectionTick); onSelect(it) },
                onReselect = null, onExpand = {}, compactProgress = expanded, backdrop = source,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            ZeroGlassSurface(Modifier.fillMaxWidth()) {
                Row { labels.forEachIndexed { index, label ->
                    TextButton({ onSelect(index) }, Modifier.weight(1f)) {
                        Text(label.first, fontWeight = if (index == selected) FontWeight.Bold else null)
                    }
                } }
            }
        }
    }
}

@Composable
private fun DockSlot(modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxWidth().navigationBarsPadding().imePadding(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
            contentAlignment = Alignment.Center, content = content)
    }
}

@Composable
internal fun ActionDock(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val source = LocalZeroGlassBackdrop.current
    DockSlot(modifier) {
        if (source != null && LocalZeroGlassSettings.current.enabled) {
            GlasmioBottomToolbar(modifier = Modifier.fillMaxWidth(), backdrop = source, content = content)
        } else {
            ZeroGlassSurface(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically, content = content) }
        }
    }
}
