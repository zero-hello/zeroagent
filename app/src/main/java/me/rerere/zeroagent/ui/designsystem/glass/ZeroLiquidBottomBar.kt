package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationScrollState
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationScrollHint
import io.github.neoruaa.glasmio.ui.GlasmioSearchToolbar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic

@Immutable
data class ZeroLiquidNavItem(val label: String, val icon: ImageVector)

internal const val ZeroDockLensTag = "zero-dock-lens"

/** Glasmio owns the floating contact, press, tracking and release. Destinations only
 * receive the resolved key on up. Search is a detached action outside the tab stack. */
@Composable
fun ZeroLiquidBottomBar(
    items: List<ZeroLiquidNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    searching: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchToggle: () -> Unit,
    modifier: Modifier = Modifier,
    navigationScroll: GlasmioNavigationScrollState? = null,
) {
    if (items.isEmpty()) return
    val view = LocalView.current
    val keyboard = LocalSoftwareKeyboardController.current
    val inset = modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp)
    if (searching) {
        var edit by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
        GlasmioSearchToolbar(
            query = if (edit.text == query) edit else TextFieldValue(query, TextRange(query.length)),
            onQueryChange = {
                edit = it
                if (query != it.text) onQueryChange(it.text)
            },
            onSearch = { keyboard?.hide() },
            onCancel = onSearchToggle,
            cancelLabel = stringResource(android.R.string.cancel),
            placeholder = stringResource(R.string.agent_hub_search),
            modifier = inset.navigationBarsPadding().imePadding(),
        )
        return
    }
    val tabs = remember(items) {
        items.mapIndexed { index, item ->
            GlasmioTabItem(index, item.label, SfSymbol.House, vector = item.icon)
        }
    }
    val expanded = remember { mutableFloatStateOf(0f) }
    GlasmioNavigationBarWithTrailingItem(
        items = tabs,
        selectedKey = selectedIndex,
        trailingItem = GlasmioTabItem(tabs.size, stringResource(R.string.accessibility_search), SfSymbol.Search),
        detachTrailingItem = true,
        onSelected = { key ->
            view.zeroHaptic(ZeroHaptic.SelectionTick)
            if (key == tabs.size) onSearchToggle() else onSelect(key)
        },
        // NavigationTabMotion gives the selected item its in-place press pulse.
        onReselect = null,
        compactProgress = navigationScroll?.compactProgress ?: expanded,
        onExpand = { navigationScroll?.expand() },
        modifier = inset.glasmioNavigationScrollHint(navigationScroll?.scrollHintProgress ?: expanded)
            .navigationBarsPadding(),
    )
}
