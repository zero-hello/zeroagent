package me.rerere.zeroagent.ui.mochi

import androidx.compose.foundation.clickable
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
import ui.feice.mochi.basic.*
import ui.feice.mochi.list.MochiListRow
import kotlinx.collections.immutable.toImmutableList

internal class MenuCommand(
    val title: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val checked: Boolean? = null,
    val onClick: () -> Unit,
)

internal val LocalMenuHost = staticCompositionLocalOf<RouteMenus?> { null }

/** A long press belongs to the message list, but its menu must be owned by the
 * route overlay. The immutable touch sample crosses that boundary without pixels. */
internal class RouteMenus {
    private class Request(
        val owner: LayoutCoordinates,
        val center: Offset,
        val actions: List<MenuCommand>,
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
        entries: List<MenuCommand>,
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

    private fun chooseReactionAction(menu: Request, action: () -> Unit) {
        if (request !== menu) return
        request = null
        action()
    }

    @Composable
    fun Overlay() {
        val menu = request ?: return
        key(menu) {
            ActionDialog(onDismissRequest = { request = null }) {
                Column(Modifier.fillMaxWidth()) {
                    if (menu.reactions.isNotEmpty()) {
                        val reactions = remember(menu) { menu.reactions.map { emoji ->
                            MochiReactionItem(id = emoji, contentDescription = emoji) { Text(emoji) }
                        }.toImmutableList() }
                        MochiReactionBar(items = reactions, selectedIndex = menu.reactions.indexOf(menu.selectedReaction),
                            onSelect = { index -> chooseReactionAction(menu) { menu.react?.invoke(menu.reactions[index]) } })
                    }
                    CommandRows(menu.actions) { chooseReactionAction(menu, it) }
                }
            }
        }
    }
}

@Composable
private fun CommandRows(actions: List<MenuCommand>, choose: (() -> Unit) -> Unit) {
    actions.forEach { entry ->
        MochiListRow(title = entry.title, checked = entry.checked == true, destructive = entry.destructive,
            leading = { Icon(entry.icon, null, Modifier.size(20.dp)) }, onClick = { choose(entry.onClick) })
    }
}

@Composable
internal fun AnchoredActions(
    expanded: Boolean, onExpandedChange: (Boolean) -> Unit, modifier: Modifier = Modifier,
    anchorEnabled: Boolean = true, anchor: @Composable (() -> Unit) -> Unit,
    content: @Composable ColumnScope.(Boolean, () -> Unit) -> Unit,
) {
    val host = LocalMenuHost.current
    DisposableEffect(host, expanded) {
        val owner = Any()
        if (expanded) host?.menuOpened(owner)
        onDispose { host?.menuClosed(owner) }
    }
    MochiPopoverBox(expanded = expanded, onExpandedChange = onExpandedChange, modifier = modifier,
        popover = { content(expanded) { onExpandedChange(false) } },
        anchor = { anchor { if (anchorEnabled) onExpandedChange(!expanded) } },
    )
}

@Composable
internal fun ActionMenu(
    icon: ImageVector,
    description: String,
    actions: List<MenuCommand>,
    modifier: Modifier = Modifier,
    anchorModifier: Modifier = Modifier,
    iconTint: Color? = null,
    modelControls: (@Composable (choose: (() -> Unit) -> Unit) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    AnchoredActions(expanded, { expanded = it }, modifier, anchor = { open ->
        MochiIconButton(onClick = open, modifier = anchorModifier) {
            Icon(icon, description, Modifier.size(22.dp), tint = iconTint ?: LocalContentColor.current)
        }
    }) { _, close ->
        val choose: (() -> Unit) -> Unit = { action -> if (expanded) { close(); action() } }
        modelControls?.invoke(choose)
        CommandRows(actions, choose)
    }
}
