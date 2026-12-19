package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
    AnimatedContent(
        targetState = searching,
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
        transitionSpec = {
            // No horizontal page movement. Leave room for the existing raised lens.
            ((fadeIn(tween(150, delayMillis = 65)) + scaleIn(tween(210), initialScale = .95f)) togetherWith
                (fadeOut(tween(95)) + scaleOut(tween(140), targetScale = .97f)))
                .using(SizeTransform(clip = false) { _, _ -> tween(200) })
        },
        label = "Dock search",
    ) { showSearch ->
        if (showSearch) {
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
        } else {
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
