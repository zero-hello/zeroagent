package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import io.github.neoruaa.glasmio.glass.captureGlassPress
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
import androidx.compose.runtime.rememberCoroutineScope
import io.github.neoruaa.glasmio.glass.InteractiveHighlight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize

/** Keep the page's actions in the Scaffold foreground while its list scrolls underneath. */
internal class ZeroStripHost {
    private class Slot(val content: State<@Composable BoxScope.() -> Unit>) {
        var touch by mutableStateOf<InteractiveHighlight?>(null)
        var opacity: State<Float>? = null
        val lifted = androidx.compose.runtime.derivedStateOf {
            touch?.let { it.isPressed || kotlin.math.abs(it.pressProgress) > .001f || it.offset.getDistanceSquared() > .25f } == true
        }
        var foregroundReady by mutableStateOf(false)
        var frame: LayoutCoordinates? = null
        var size by mutableStateOf(IntSize.Zero)
        var offset by mutableStateOf(Offset.Zero)
        var visible by mutableStateOf(Rect.Zero)

        fun position(root: LayoutCoordinates?) {
            val anchor = frame ?: return
            if (root?.isAttached == true && anchor.isAttached && root.findRootCoordinates() === anchor.findRootCoordinates()) {
                val clipped = root.localBoundingBoxOf(anchor, clipBounds = true)
                // The anchor is the resting hit target. Only real ancestor clips should
                // trim Glasmio's lift, not the four edges of the untouched button.
                visible = if (clipped.isEmpty) Rect.Zero else {
                    val bounds = root.localBoundingBoxOf(anchor, clipBounds = false)
                    Rect(
                        left = if (clipped.left > bounds.left + .5f) clipped.left else 0f,
                        top = if (clipped.top > bounds.top + .5f) clipped.top else 0f,
                        right = if (clipped.right < bounds.right - .5f) clipped.right else root.size.width.toFloat(),
                        bottom = if (clipped.bottom < bounds.bottom - .5f) clipped.bottom else root.size.height.toFloat(),
                    )
                }
                size = anchor.size
                offset = root.localPositionOf(anchor, Offset.Zero)
            } else {
                // A transition can detach a lazy item before its slot is disposed.
                visible = Rect.Zero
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
        enabled: Boolean,
        observeContentPress: Boolean,
        onClick: (() -> Unit)?,
        onLongClick: (() -> Unit)?,
        surface: @Composable (@Composable BoxScope.() -> Unit) -> Unit,
        content: @Composable BoxScope.() -> Unit,
    ) {
        val glyphs = rememberGraphicsLayer()
        val scope = rememberCoroutineScope()
        val touch = remember(scope, enabled, onClick != null, observeContentPress) { InteractiveHighlight(scope) }
        val clickSource = if (enabled && onClick != null) touch.rememberClickSource() else null
        val tracking = when {
            clickSource != null -> touch.positionModifier
            enabled && observeContentPress && onClick == null -> touch.gestureModifier
            else -> Modifier
        }
        val slot = rememberSlot {
            CompositionLocalProvider(LocalInlineHighlight provides touch) {
                surface { Spacer(Modifier.fillMaxSize().drawWithContent { drawLayer(glyphs) }) }
            }
        }
        slot.touch = touch
        slot.opacity = LocalInlineGlassOpacity.current
        Box(
            modifier.then(if (onClick != null && onLongClick == null) Modifier.captureGlassPress(clickSource, onClick) else Modifier)
                .withAction(enabled, onClick, onLongClick, clickSource)
                .then(tracking)
                .onGloballyPositioned {
                    slot.frame = it
                    slot.position(root)
                }
                .drawWithContent {
                    glyphs.record { this@drawWithContent.drawContent() }
                    // The first layout discovers the anchor. Keep its labels visible until
                    // the sibling owns them, then remove them from the backdrop capture.
                    if (!slot.foregroundReady) drawLayer(glyphs)
                },
            contentAlignment = alignment,
            content = content,
        )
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
                        DisposableEffect(slot) {
                            slot.foregroundReady = true
                            onDispose { slot.foregroundReady = false }
                        }
                        Layout(
                            modifier = Modifier.fillMaxSize().zIndex(if (slot.lifted.value) 1f else 0f).drawWithContent {
                                val clip = slot.visible
                                if (!clip.isEmpty && slot.lifted.value) drawContent()
                                else if (!clip.isEmpty) clipRect(clip.left, clip.top, clip.right, clip.bottom) {
                                    this@drawWithContent.drawContent()
                                }
                            },
                            content = { Box(content = slot.content.value) },
                        ) { measurables, constraints ->
                            val panel = measurables.single().measure(Constraints.fixed(size.width, size.height))
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                panel.placeWithLayer(0, 0) {
                                    alpha = slot.opacity?.value ?: 1f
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

internal val LocalInlineGlassOpacity = staticCompositionLocalOf<State<Float>?> { null }
internal val LocalInlineHighlight = staticCompositionLocalOf<InteractiveHighlight?> { null }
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
        ZeroGlassSurface(modifier, role = GlassRole.Dock) {
            Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (leadingContent != null) AnimatedVisibility(expanded) { leadingContent() }
                content()
            }
        }
    }
    if (host == null) actions() else host.Register(Modifier.matchParentSize(), actions)
}
