package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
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
    val inset = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp)
    val focus = LocalFocusManager.current
    val toolbar = LocalTextToolbar.current
    var showSearch by remember { mutableStateOf(searching) }
    val expansion = remember { Animatable(if (searching) 1f else 0f) }
    var edit by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    fun releaseSearch() {
        edit = TextFieldValue(query, TextRange(query.length))
        toolbar.hide()
        focus.clearFocus(force = true)
        keyboard?.hide()
    }
    LaunchedEffect(searching) {
        if (!searching && showSearch) releaseSearch()
        if (searching) showSearch = true
        expansion.animateTo(if (searching) 1f else 0f, spring(.64f, 380f, .003f))
        if (!searching) showSearch = false
    }
    Box(modifier.fillMaxWidth().navigationBarsPadding().imePadding(), contentAlignment = Alignment.BottomEnd) {
        if (showSearch) {
            // Only the field's constraint changes. Keep the navigation labels full size.
            val field = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp).layout { child, limits ->
                val p = expansion.value.coerceIn(0f, 1.07f)
                val d = 48.dp.roundToPx().coerceAtMost(limits.maxWidth)
                val width = (d + (limits.maxWidth - d) * p).roundToInt()
                val body = child.measure(Constraints.fixedWidth(width).copy(maxHeight = limits.maxHeight))
                layout(width.coerceAtMost(limits.maxWidth), body.height) {
                    body.placeRelative((limits.maxWidth - width).coerceAtMost(0), 0)
                }
            }
            GlasmioSearchToolbar(
                query = if (edit.text == query) edit else TextFieldValue(query, TextRange(query.length)),
                onQueryChange = {
                    edit = it
                    if (query != it.text) onQueryChange(it.text)
                },
                onSearch = { keyboard?.hide() },
                onCancel = { releaseSearch(); onSearchToggle() },
                cancelLabel = stringResource(android.R.string.cancel),
                placeholder = stringResource(R.string.agent_hub_search),
                modifier = field,
                enabled = searching,
                autoFocus = searching,
                morphProgress = expansion.value,
            )
        }
        val dockVisible by remember { derivedStateOf { expansion.value < .27f } }
        if (dockVisible) {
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
                modifier = inset.graphicsLayer {
                    val t = (expansion.value / .27f).coerceIn(0f, 1f)
                    translationY = t * 10.dp.toPx()
                    alpha = 1f - t
                }.glasmioNavigationScrollHint(navigationScroll?.scrollHintProgress ?: expanded),
            )
        }
    }
}

/** Sub-pages use the same native draggable lens as the root, without its detached search button. */
@Composable
internal fun PageDock(selected: Int, onSelect: (Int) -> Unit, vararg labels: Pair<String, ImageVector>) {
    val items = labels.mapIndexed { index, (label, icon) -> GlasmioTabItem(index, label, SfSymbol.House, vector = icon) }
    val view = LocalView.current
    val source = LocalZeroGlassBackdrop.current
    val expanded = remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center) {
        if (source != null && LocalZeroGlassSettings.current.enabled) {
            io.github.neoruaa.glasmio.ui.GlasmioNavigationBar(items, selected,
                onSelected = { view.zeroHaptic(ZeroHaptic.SelectionTick); onSelect(it) },
                onExpand = {}, compactProgress = expanded, compactSize = 50.dp,
                modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(), backdrop = source)
        } else {
            ZeroGlassSurface(Modifier.fillMaxWidth(), role = GlassRole.Dock) {
                Row { labels.forEachIndexed { index, label ->
                    androidx.compose.material3.TextButton({ onSelect(index) }, Modifier.weight(1f)) {
                        androidx.compose.material3.Text(label.first, fontWeight = if (index == selected) androidx.compose.ui.text.font.FontWeight.Bold else null)
                    }
                } }
            }
        }
    }
}

@Composable
internal fun ActionDock(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.navigationBarsPadding().imePadding().padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        ZeroGlassSurface(Modifier.widthIn(max = 640.dp).fillMaxWidth(), role = GlassRole.Dock,
            shape = com.kyant.capsule.ContinuousRoundedRectangle(30.dp), content = content)
    }
}
