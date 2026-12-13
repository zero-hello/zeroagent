package me.rerere.zeroagent.ui.designsystem.glass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import kotlin.math.roundToInt

internal class ZeroLiquidMenuAction(
    val title: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

internal val LocalZeroMenuHost = staticCompositionLocalOf<ZeroMenuHost?> { null }

internal const val MenuRevealThreshold = .35f
internal const val MenuRevealMillis = 120
internal const val MenuDismissMillis = 80
internal class ZeroMenuHost {
    private var anchor by mutableStateOf<LayoutCoordinates?>(null)
    private var actions = emptyList<ZeroLiquidMenuAction>()

    private var pointInAnchor: Offset? = null
    private var reactions: List<String> = emptyList()
    private var selectedReaction: String? = null
    private var react: ((String) -> Unit)? = null

    fun show(at: LayoutCoordinates, entries: List<ZeroLiquidMenuAction>, point: Offset? = null,
             emojis: List<String> = emptyList(), selected: String? = null, onReact: ((String) -> Unit)? = null) {
        if (!at.isAttached || anchor != null) return
        pointInAnchor = point
        reactions = emojis
        selectedReaction = selected
        react = onReact
        actions = entries
        anchor = at
    }

    fun detach(at: LayoutCoordinates?) {
        if (anchor === at) {
            anchor = null
            actions = emptyList()
            react = null
            reactions = emptyList()
        }
    }

    @Composable
    fun Overlay() {
        val target = anchor ?: return
        val expansion = remember { Animatable(0f) }
        val opacity = remember { Animatable(0f) }
        var closing by remember { mutableStateOf(false) }
        var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
        var origin by remember { mutableStateOf<Offset?>(null) }
        var left by remember { mutableStateOf(false) }
        var bottom by remember { mutableStateOf(false) }
        val colors = ZeroTheme.colors
        val actionsEnabled by remember { derivedStateOf { !closing && opacity.value >= .95f } }
        val showBody by remember { derivedStateOf { !closing || opacity.value > 0f } }
        BackHandler { closing = true }
        LaunchedEffect(closing) {
            if (closing) {
                opacity.animateTo(0f, tween(MenuDismissMillis))
                expansion.animateTo(0f, tween(140, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
                detach(target)
                pending?.invoke()
            } else {
                launch { expansion.animateTo(1f, spring(.81f, 460f)) }
                snapshotFlow { expansion.value }.first { it >= MenuRevealThreshold }
                opacity.animateTo(1f, tween(MenuRevealMillis))
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize().zIndex(50f).onGloballyPositioned { host ->
            if (target.isAttached) {
                val center = host.localPositionOf(target, pointInAnchor ?: Offset(target.size.width / 2f, target.size.height / 2f))
                left = center.x < host.size.width / 2f
                bottom = center.y > host.size.height / 2f
                origin = center
            }
        }.pointerInput(Unit) { detectTapGestures { closing = true } }) {
            val point = origin ?: return@BoxWithConstraints
            val width = minOf(maxWidth, if (reactions.isEmpty()) 238.dp else 296.dp)
            val height = minOf(maxHeight, 12.dp + 52.dp * actions.size + if (reactions.isEmpty()) 0.dp else 48.dp)
            val density = LocalDensity.current
            val w = with(density) { width.toPx() }
            val h = with(density) { height.toPx() }
            if (w < 1f || h < 1f) return@BoxWithConstraints
            val x = (point.x - if (left) 0f else w).coerceIn(0f, (constraints.maxWidth - w).coerceAtLeast(0f))
            val y = (point.y - if (bottom) h else 0f).coerceIn(0f, (constraints.maxHeight - h).coerceAtLeast(0f))
            val pivot = TransformOrigin(
                ((point.x - x) / w).coerceIn(0f, 1f),
                ((point.y - y) / h).coerceIn(0f, 1f),
            )
            val seed = minOf(with(density) { 48.dp.toPx() }, w, h)
            val seedLeft = point.x - seed / 2f
            val seedTop = point.y - seed / 2f
            fun panelPosition(progress: Float, panelWidth: Int, panelHeight: Int): IntOffset =
                IntOffset(
                    (seedLeft + (x - seedLeft) * progress).roundToInt()
                        .coerceIn(0, (constraints.maxWidth - panelWidth).coerceAtLeast(0)),
                    (seedTop + (y - seedTop) * progress).roundToInt()
                        .coerceIn(0, (constraints.maxHeight - panelHeight).coerceAtLeast(0)),
                )
            // The renderer receives the panel's real position and size for every frame.
            // Only the glass changes size; glyphs stay at their full size as they fade.
            Layout(
                modifier = Modifier.fillMaxSize(),
                content = {
                    ZeroGlassSurface(
                        modifier = Modifier.fillMaxSize().testTag("zero-menu").graphicsLayer {
                            alpha = (expansion.value * 4f).coerceIn(0f, 1f)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                        shape = RoundedCornerShape(22.dp),
                        role = GlassRole.Menu,
                        anchor = pivot,
                        morphProgress = { expansion.value.coerceIn(0f, 1f) },
                    ) {}
                    Layout(
                        modifier = Modifier.graphicsLayer {
                            clip = true
                            alpha = opacity.value
                        },
                        content = {
                            Column(Modifier.fillMaxWidth()) {
                                if (!showBody) return@Column
                                if (reactions.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                                    reactions.forEach { emoji ->
                                        Box(
                                            Modifier.weight(1f).height(48.dp)
                                                .semantics { selected = emoji == selectedReaction }
                                                .clickable(enabled = actionsEnabled) {
                                                    if (closing) return@clickable
                                                    val callback = react
                                                    pending = { callback?.invoke(emoji) }
                                                    closing = true
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) { Text(emoji) }
                                    }
                                }
                                actions.forEach { entry ->
                                    val ink = if (entry.destructive) colors.destructive else colors.textPrimary
                                    Row(
                                        Modifier.fillMaxWidth().height(52.dp).clickable(enabled = actionsEnabled) {
                                            if (closing) return@clickable
                                            pending = entry.onClick
                                            closing = true
                                        }.padding(horizontal = 18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(entry.icon, null, Modifier.size(21.dp), tint = ink)
                                        Text(entry.title, color = ink, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        },
                    ) { measurables, viewport ->
                        val body = measurables.single().measure(Constraints.fixed(w.roundToInt(), h.roundToInt()))
                        layout(viewport.maxWidth, viewport.maxHeight) {
                            val progress = expansion.value.coerceIn(0f, 1f)
                            val panel = panelPosition(progress, viewport.maxWidth, viewport.maxHeight)
                            body.place(x.roundToInt() - panel.x, y.roundToInt() - panel.y)
                        }
                    }
                },
            ) { measurables, available ->
                val progress = expansion.value.coerceIn(0f, 1f)
                val panelWidth = (seed + (w - seed) * progress).roundToInt().coerceAtLeast(1)
                val panelHeight = (seed + (h - seed) * progress).roundToInt().coerceAtLeast(1)
                val panelSize = Constraints.fixed(panelWidth, panelHeight)
                val surfaces = measurables.map { it.measure(panelSize) }
                layout(available.maxWidth, available.maxHeight) {
                    val panel = panelPosition(progress, panelWidth, panelHeight)
                    surfaces.forEach { it.place(panel.x, panel.y) }
                }
            }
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
) {
    val host = LocalZeroMenuHost.current
    var at by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var standalone by remember { mutableStateOf(false) }
    DisposableEffect(host) { onDispose { host?.detach(at) } }
    Box(modifier.onGloballyPositioned { at = it }) {
        ZeroGlassSurface(shape = CircleShape, role = buttonRole) {
            IconButton(onClick = {
                if (host == null) standalone = true else at?.let { host.show(it, actions) }
            }, modifier = anchorModifier.size(48.dp)) {
                Icon(icon, description, Modifier.size(22.dp), tint = ZeroTheme.colors.textPrimary)
            }
        }
        if (host == null) DropdownMenu(expanded = standalone, onDismissRequest = { standalone = false }) {
            actions.forEach { item ->
                DropdownMenuItem(text = { Text(item.title) }, leadingIcon = { Icon(item.icon, null) },
                    onClick = { standalone = false; item.onClick() })
            }
        }
    }
}
