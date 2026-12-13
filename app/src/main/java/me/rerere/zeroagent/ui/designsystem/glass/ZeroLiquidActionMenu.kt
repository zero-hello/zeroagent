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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import kotlin.math.roundToInt

internal class ZeroLiquidMenuAction(
    val title: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

internal val LocalZeroMenuHost = staticCompositionLocalOf<ZeroMenuHost?> { null }

internal class ZeroMenuHost {
    private var anchor by mutableStateOf<LayoutCoordinates?>(null)
    private var actions = emptyList<ZeroLiquidMenuAction>()

    fun show(at: LayoutCoordinates, entries: List<ZeroLiquidMenuAction>) {
        actions = entries
        anchor = at
    }

    fun detach(at: LayoutCoordinates?) { if (anchor === at) anchor = null }

    @Composable
    fun Overlay() {
        val target = anchor ?: return
        val scale = remember { Animatable(.22f) }
        val opacity = remember { Animatable(0f) }
        var closing by remember { mutableStateOf(false) }
        var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
        var origin by remember { mutableStateOf<Offset?>(null) }
        var left by remember { mutableStateOf(false) }
        var bottom by remember { mutableStateOf(false) }
        val colors = ZeroTheme.colors
        BackHandler { closing = true }
        LaunchedEffect(closing) {
            if (closing) {
                opacity.animateTo(0f, tween(80))
                scale.animateTo(.22f, tween(115, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
                anchor = null
                pending?.invoke()
            } else {
                launch { scale.animateTo(1f, spring(.81f, 460f)) }
                opacity.animateTo(1f, tween(105, delayMillis = 100))
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize().zIndex(50f).onGloballyPositioned { host ->
            if (target.isAttached) {
                val center = host.localPositionOf(target, Offset(target.size.width / 2f, target.size.height / 2f))
                left = center.x < host.size.width / 2f
                bottom = center.y > host.size.height / 2f
                origin = center
            }
        }.pointerInput(Unit) { detectTapGestures { closing = true } }) {
            val point = origin ?: return@BoxWithConstraints
            val width = minOf(maxWidth, 238.dp)
            val height = 12.dp + 52.dp * actions.size
            val bounds = constraints
            ZeroGlassSurface(
                Modifier.absoluteOffset {
                    val x = point.x - if (left) 0f else width.toPx()
                    val y = point.y - if (bottom) height.toPx() else 0f
                    IntOffset(x.roundToInt().coerceIn(0, (bounds.maxWidth - width.roundToPx()).coerceAtLeast(0)),
                        y.roundToInt().coerceIn(0, (bounds.maxHeight - height.roundToPx()).coerceAtLeast(0)))
                }.width(width).height(height).testTag("zero-menu").graphicsLayer {
                    transformOrigin = TransformOrigin(if (left) 0f else 1f, if (bottom) 1f else 0f)
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = ((scale.value - .22f) * 3f).coerceIn(0f, 1f)
                },
                shape = RoundedCornerShape(22.dp + 32.dp * (1f - scale.value.coerceIn(0f, 1f))),
                overText = true,
            ) {
                Column(Modifier.fillMaxWidth().graphicsLayer { alpha = opacity.value }) {
                    actions.forEach { entry ->
                        val ink = if (entry.destructive) colors.destructive else colors.textPrimary
                        Row(Modifier.fillMaxWidth().height(52.dp).clickable(enabled = !closing) {
                            pending = entry.onClick
                            closing = true
                        }.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(entry.icon, null, Modifier.size(21.dp), tint = ink)
                            Text(entry.title, color = ink, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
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
) {
    val host = LocalZeroMenuHost.current
    var at by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var standalone by remember { mutableStateOf(false) }
    DisposableEffect(host) { onDispose { host?.detach(at) } }
    Box(modifier.onGloballyPositioned { at = it }) {
        ZeroGlassSurface(shape = CircleShape, overText = true) {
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
