package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** Keep the page's actions in the Scaffold foreground while its pager moves underneath. */
internal class ZeroStripHost {
    private class Slot(val content: State<@Composable BoxScope.() -> Unit>) {
        var frame: LayoutCoordinates? = null
        var size by mutableStateOf(IntSize.Zero)
        var offset by mutableStateOf(Offset.Zero)
        var visible by mutableStateOf(Rect.Zero)

        fun position(root: LayoutCoordinates?) {
            val anchor = frame ?: return
            if (root?.isAttached == true && anchor.isAttached && root.findRootCoordinates() === anchor.findRootCoordinates()) {
                visible = root.localBoundingBoxOf(anchor, clipBounds = true)
                size = anchor.size
                offset = root.localPositionOf(anchor, Offset.Zero)
            }
        }
    }

    private var root: LayoutCoordinates? = null
    private val slots = mutableStateListOf<Slot>()

    @Composable
    private fun rememberSlot(content: @Composable BoxScope.() -> Unit): Slot {
        val current = rememberUpdatedState(content)
        val slot = remember(this) { Slot(current) }
        DisposableEffect(slot) {
            slots.add(slot)
            onDispose { slots.remove(slot) }
        }
        return slot
    }

    @Composable
    fun Register(modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
        val slot = rememberSlot(content)
        Spacer(modifier.onGloballyPositioned { slot.frame = it; slot.position(root) })
    }

    // Keep layout, hit testing and accessibility in the lazy item. Only its glyphs are
    // recorded locally. The glass and glyphs are painted by the page sibling, never
    // by the backdrop they read. This also works for variable-width capsule labels.
    @Composable
    fun Inline(
        modifier: Modifier,
        alignment: Alignment,
        surface: @Composable (@Composable BoxScope.() -> Unit) -> Unit,
        content: @Composable BoxScope.() -> Unit,
    ) {
        val glyphs = rememberGraphicsLayer()
        val touch = rememberGlassTouch()
        val slot = rememberSlot {
            CompositionLocalProvider(LocalGlassControlTouch provides touch) {
                surface { Spacer(Modifier.fillMaxSize().drawWithContent { drawLayer(glyphs) }) }
            }
        }
        Box(modifier.then(touch.observer).onGloballyPositioned {
            slot.frame = it
            slot.position(root)
        }.drawWithContent {
            glyphs.record { this@drawWithContent.drawContent() }
        }, contentAlignment = alignment, content = content)
    }

    @Composable
    fun Overlay() {
        if (slots.isEmpty()) return
        Box(Modifier.fillMaxSize().onGloballyPositioned { host ->
            root = host
            slots.forEach { it.position(host) }
        }.graphicsLayer { clip = true }) {
            slots.forEach { slot ->
                key(slot) {
                    val size = slot.size
                    if (size.width > 0 && size.height > 0) {
                        Layout(
                            modifier = Modifier.fillMaxSize().drawWithContent {
                                val clip = slot.visible
                                if (!clip.isEmpty) clipRect(clip.left, clip.top, clip.right, clip.bottom) {
                                    this@drawWithContent.drawContent()
                                }
                            },
                            content = { Box(content = slot.content.value) },
                        ) { measurables, constraints ->
                            val panel = measurables.single().measure(Constraints.fixed(size.width, size.height))
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                panel.placeWithLayer(0, 0) {
                                    translationX = slot.offset.x
                                    translationY = slot.offset.y
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal val LocalZeroStripHost = staticCompositionLocalOf<ZeroStripHost?> { null }

@Composable
internal fun BoxScope.ZeroFloatingActionStrip(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val host = LocalZeroStripHost.current
    val actions: @Composable BoxScope.() -> Unit = {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leadingContent != null) AnimatedVisibility(expanded) { leadingContent() }
            content()
        }
    }
    if (host == null) actions() else host.Register(Modifier.matchParentSize(), actions)
}
