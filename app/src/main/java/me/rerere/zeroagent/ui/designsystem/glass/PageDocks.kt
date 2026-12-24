package me.rerere.zeroagent.ui.designsystem.glass

import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.NavigationBarSurfaceHeight
import io.github.neoruaa.glasmio.ui.GlasmioBottomToolbar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic

// Use the same tab geometry as the home bar. No item is a trailing action.
@Composable
internal fun PageDock(selected: Int, onSelect: (Int) -> Unit, vararg labels: Pair<String, SfSymbol>) {
    val items = labels.mapIndexed { index, (label, icon) -> GlasmioTabItem(index, label, icon) }
    val view = LocalView.current
    val source = LocalZeroGlassBackdrop.current
    val expanded = remember { mutableFloatStateOf(0f) }
    DockSlot(Modifier) {
        if (source != null && LocalZeroGlassSettings.current.enabled) {
            GlasmioNavigationBar(
                items = items, compactSize = NavigationBarSurfaceHeight,
                selectedKey = selected, onSelected = { view.zeroHaptic(ZeroHaptic.SelectionTick); onSelect(it) },
                onReselect = null, onExpand = {}, compactProgress = expanded, backdrop = source,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            ZeroGlassSurface(Modifier.fillMaxWidth()) {
                Row { labels.forEachIndexed { index, label ->
                    GlasmioButton(size = GlasmioButtonSize.Small, onClick = { onSelect(index) }, modifier = Modifier.weight(1f)) {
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
