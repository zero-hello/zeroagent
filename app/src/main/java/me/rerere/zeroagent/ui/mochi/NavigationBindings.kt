package me.rerere.zeroagent.ui.mochi

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.glass.render.backdrops.*
import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.trackBackdropPosition
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.NavigationBarSurfaceHeight
import io.github.neoruaa.glasmio.icons.SfSymbol
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic

private val LocalDockSource = staticCompositionLocalOf<LayerBackdrop?> { null }

/** Capture only on screens that actually contain a navigation bar. */
@Composable
internal fun DockSource(active: Boolean, content: @Composable (Modifier) -> Unit) {
    if (!active) { content(Modifier); return }
    val source = rememberLayerBackdrop()
    CompositionLocalProvider(LocalDockSource provides source) {
        content(Modifier.glassBackdropSource(source).trackBackdropPosition(source))
    }
}

@Composable
private fun dockColors() = MochiTheme.colorScheme.let { c ->
    remember(c) { defaultGlassColors(c.isDark, c.primary).copy(content = c.onSurface, groupedBackground = c.background) }
}

@Composable
fun PreferenceSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    touchTarget: Dp = 48.dp,
    interactionSource: MutableInteractionSource? = null,
) {
    val feedback = rememberZeroFeedback()
    // This switch can itself be part of the sampled page. Combine only the
    // surrounding surface colour and Glasmio's live rail, never its parent layer.
    val surround = rememberCanvasBackdrop(AppPalette.colors.surface)
    // A parent preference can own the tap. Keep just the state on its read-only switch.
    val target = if (onCheckedChange != null) modifier else modifier.clearAndSetSemantics {
        role = Role.Switch
        toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
    }
    Box(target.sizeIn(minWidth = touchTarget, minHeight = touchTarget), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalGlassColors provides dockColors()) { GlasmioSwitch(
            checked = checked,
            enabled = enabled && onCheckedChange != null,
            onCheckedChange = { next ->
                if (onCheckedChange != null && next != checked) {
                    feedback(ZeroFeedbackEvent.Toggle)
                    onCheckedChange(next)
                }
            },
            backdrop = surround,
            onTintColor = ZeroAccentBlue,
        ) }
    }
}

@Immutable
data class DockDestination(val label: String, val icon: SfSymbol)

@Composable
fun DestinationBar(
    items: List<DockDestination>, selectedIndex: Int, onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier, onItemBounds: ((Int, androidx.compose.ui.geometry.Rect) -> Unit)? = null,
) {
    if (items.isEmpty()) return
    val view = LocalView.current
    val tabs = remember(items) { items.mapIndexed { index, item ->
        GlasmioTabItem(index, label = "", symbol = item.icon, contentDescription = item.label)
    } }
    val expanded = remember { mutableFloatStateOf(0f) }
    val source = LocalDockSource.current ?: rememberCanvasBackdrop(MochiTheme.colorScheme.background)
    CompositionLocalProvider(LocalGlassColors provides dockColors()) {
        GlasmioNavigationBar(
            items = tabs, backdrop = source, onItemBoundsChanged = onItemBounds,
            selectedKey = selectedIndex, onSelected = { key ->
                if (key != selectedIndex) { view.zeroHaptic(ZeroHaptic.SelectionTick); onSelect(key) }
            },
            onExpand = {}, compactProgress = expanded, compactSize = NavigationBarSurfaceHeight,
            modifier = modifier.navigationBarsPadding().imePadding().widthIn(max = 600.dp).fillMaxWidth()
                .padding(horizontal = 16.dp).padding(bottom = 8.dp),
        )
    }
}

@Composable
internal fun PageDock(selected: Int, onSelect: (Int) -> Unit, vararg labels: Pair<String, SfSymbol>) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        DestinationBar(labels.map { DockDestination(it.first, it.second) }, selected, onSelect)
    }
}
