package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.NavigationBarSurfaceHeight
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic

@Immutable
data class ZeroLiquidNavItem(val label: String, val icon: SfSymbol)

/** The dock always stays expanded. Drag position and velocity belong to Glasmio. */
@Composable
fun ZeroLiquidBottomBar(
    items: List<ZeroLiquidNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onItemBounds: ((Int, androidx.compose.ui.geometry.Rect) -> Unit)? = null,
) {
    if (items.isEmpty()) return
    val view = LocalView.current
    val tabs = remember(items) {
        items.mapIndexed { index, item -> GlasmioTabItem(index, item.label, item.icon) }
    }
    val expanded = remember { mutableFloatStateOf(0f) }
    GlasmioNavigationBar(
        items = tabs,
        onItemBoundsChanged = onItemBounds,
        selectedKey = selectedIndex,
        onSelected = { key ->
            view.zeroHaptic(ZeroHaptic.SelectionTick)
            onSelect(key)
        },
        onExpand = {},
        compactProgress = expanded,
        compactSize = NavigationBarSurfaceHeight,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp).navigationBarsPadding(),
    )
}
