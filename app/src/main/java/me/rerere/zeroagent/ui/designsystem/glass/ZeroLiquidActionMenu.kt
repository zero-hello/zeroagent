package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.kyant.capsule.ContinuousRoundedRectangle
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import me.rerere.zeroagent.ui.designsystem.ZeroGlassIconAction
import me.rerere.zeroagent.ui.designsystem.ZeroTheme

internal class ZeroLiquidMenuAction(
    val title: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val checked: Boolean? = null,
    val onClick: () -> Unit,
)

internal val LocalZeroMenuHost = staticCompositionLocalOf<ZeroMenuHost?> { null }

/** A long press belongs to the message list, but its menu must be owned by the
 * route overlay. The immutable touch sample crosses that boundary without pixels. */
internal class ZeroMenuHost {
    private class Request(
        val owner: LayoutCoordinates,
        val center: Offset,
        val actions: List<ZeroLiquidMenuAction>,
        val reactions: List<String>,
        val selectedReaction: String?,
        val react: ((String) -> Unit)?,
    )

    private var request by mutableStateOf<Request?>(null)

    // A sibling floating control (e.g. jump to latest) can outlive a scroll gesture
    // and appear behind a modal popup. Keep it out through the final closing frame.
    private val anchoredMenus = mutableStateListOf<Any>()
    val isMenuVisible: Boolean get() = request != null || anchoredMenus.isNotEmpty()

    fun menuOpened(owner: Any) {
        if (owner !in anchoredMenus) anchoredMenus.add(owner)
    }

    fun menuClosed(owner: Any) {
        anchoredMenus.remove(owner)
    }

    fun show(
        at: LayoutCoordinates,
        entries: List<ZeroLiquidMenuAction>,
        point: Offset? = null,
        emojis: List<String> = emptyList(),
        selected: String? = null,
        onReact: ((String) -> Unit)? = null,
    ) {
        if (!at.isAttached || request != null) return
        val center = at.localToWindow(point ?: Offset(at.size.width * .5f, at.size.height * .5f))
        request = Request(at, center, entries, emojis, selected, onReact)
    }

    fun detach(at: LayoutCoordinates?) {
        if (request?.owner === at) request = null
    }

    @Composable
    fun Overlay() {
        val menu = request ?: return
        key(menu) {
            val radius = with(LocalDensity.current) { 16.dp.toPx() }
            LiquidMenu(
                entries = menu.actions,
                externalAnchor = Rect(menu.center, radius),
                reactions = menu.reactions,
                selectedReaction = menu.selectedReaction,
                onReact = menu.react,
                onClosed = { if (request === menu) request = null },
                anchor = {},
            )
        }
    }
}

@Composable
internal fun ZeroLiquidActionMenu(
    icon: ImageVector,
    description: String,
    actions: List<ZeroLiquidMenuAction>,
    modifier: Modifier = Modifier,
    anchorModifier: Modifier = Modifier,
    buttonRole: GlassRole = GlassRole.Header,
    iconTint: Color? = null,
    aboveAnchorGap: Dp? = null,
    modelControls: (@Composable (choose: (() -> Unit) -> Unit) -> Unit)? = null,
) {
    LiquidMenu(entries = actions, modifier = modifier, aboveAnchorGap = aboveAnchorGap, modelControls = modelControls) { open ->
        ZeroGlassIconAction(onClick = open, modifier = anchorModifier, role = buttonRole) {
            Icon(icon, description, Modifier.size(22.dp), tint = iconTint ?: LocalContentColor.current)
        }
    }
}

@Composable
private fun LiquidMenu(
    entries: List<ZeroLiquidMenuAction>,
    modifier: Modifier = Modifier,
    externalAnchor: Rect? = null,
    aboveAnchorGap: Dp? = null,
    reactions: List<String> = emptyList(),
    selectedReaction: String? = null,
    onReact: ((String) -> Unit)? = null,
    onClosed: () -> Unit = {},
    modelControls: (@Composable (choose: (() -> Unit) -> Unit) -> Unit)? = null,
    anchor: @Composable (open: () -> Unit) -> Unit,
) {
    val host = LocalZeroMenuHost.current
    val owner = remember(host) { Any() }
    DisposableEffect(host, owner) {
        onDispose { host?.menuClosed(owner) }
    }
    var expanded by remember { mutableStateOf(externalAnchor != null) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val rows = entries.size + (if (reactions.isEmpty()) 0 else 1) + (if (modelControls == null) 0 else 3)
    GlasmioMenu(
        expanded = expanded,
        onExpandedChange = { open ->
            if (open) host?.menuOpened(owner)
            expanded = open
        },
        itemCount = rows,
        modifier = modifier,
        menuWidth = if (reactions.isEmpty() && modelControls == null) 238.dp else 296.dp,
        alignToAnchorStart = aboveAnchorGap != null || externalAnchor != null,
        aboveAnchorGap = aboveAnchorGap,
        morphFromAnchor = true,
        exportChildBackdrop = false,
        externalAnchorBounds = externalAnchor,
        anchor = anchor,
        onClosed = {
            host?.menuClosed(owner)
            val action = pending
            pending = null
            onClosed()
            action?.invoke()
        },
    ) { _, close ->
        fun choose(action: () -> Unit) {
            if (!expanded || pending != null) return
            pending = action
            close()
        }
        // The popup already owns the lens. Separate the text from busy chat rows inside its rim.
        val intensity = LocalZeroGlassSettings.current.resolvedIntensity
        Column(Modifier.fillMaxWidth().background(
            ZeroTheme.colors.surface.copy(alpha = .87f - .15f * intensity), ContinuousRoundedRectangle(22.dp),
        )) {
            modelControls?.invoke { choose(it) }
            if (reactions.isNotEmpty()) {
                Row(Modifier.fillMaxWidth()) {
                    reactions.forEach { emoji ->
                        Box(
                            Modifier.weight(1f).height(44.dp)
                                .semantics { selected = emoji == selectedReaction }
                                .clickable(interactionSource = null, indication = null, role = Role.Button) {
                                    choose { onReact?.invoke(emoji) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emoji, style = if (emoji == selectedReaction) MaterialTheme.typography.headlineSmall
                                else MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
            entries.forEach { entry ->
                GlasmioMenuItem(
                    title = entry.title,
                    onClick = { choose(entry.onClick) },
                    destructive = entry.destructive,
                    checked = entry.checked,
                    rowHeight = 44.dp,
                    icon = {
                        Icon(entry.icon, null, modifier = Modifier.size(20.dp),
                            tint = if (entry.destructive) ZeroTheme.colors.destructive else ZeroTheme.colors.textPrimary)
                    },
                )
            }
        }
    }
}
