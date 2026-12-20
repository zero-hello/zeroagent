package me.rerere.zeroagent.ui.components.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.DialogProperties
import com.kyant.capsule.ContinuousRoundedRectangle
import me.rerere.zeroagent.ui.designsystem.glass.*
import me.rerere.zeroagent.ui.designsystem.rememberZeroPredictiveDismiss
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import kotlin.math.roundToInt
import androidx.compose.ui.input.nestedscroll.*
import kotlinx.coroutines.Job

internal val LocalModalExit = staticCompositionLocalOf<((() -> Unit) -> Unit)?> { null }
private data class ModalMotion(val enter: State<Float>, val back: State<Float>)
private val LocalModalMotion = staticCompositionLocalOf<ModalMotion?> { null }
private class Portal(val body: State<@Composable (Boolean) -> Unit>)
private class Layers { val stack = mutableStateListOf<Portal>() }
private val LocalLayers = staticCompositionLocalOf<Layers?> { null }
internal fun <T> handlesBack(stack: List<T>, entry: T) = stack.lastOrNull() === entry

/** One overlay owner per activity. Route locals (navigation, lifecycle, theme) travel with the slot. */
@Composable
internal fun GlassOverlayHost(content: @Composable () -> Unit) {
    if (LocalLayers.current != null) return content()
    val layers = remember { Layers() }
    val notices = remember { ToasterState() }
    CompositionLocalProvider(LocalLayers provides layers, LocalNoticeState provides notices) {
        Box(Modifier.fillMaxSize()) {
            val blocked = layers.stack.isNotEmpty()
            Box(Modifier.matchParentSize().then(if (blocked) Modifier.semantics { hideFromAccessibility() }
                .focusProperties { canFocus = false } else Modifier)) { content() }
            layers.stack.forEach { entry -> key(entry) { entry.body.value(handlesBack(layers.stack, entry)) } }
            NoticeLayer()
        }
    }
}

@Composable
private fun PortalContent(body: @Composable (Boolean) -> Unit) {
    val owner = LocalLayers.current ?: return body(true)
    val context = currentCompositionLocalContext
    val render: @Composable (Boolean) -> Unit = { top ->
        CompositionLocalProvider(context) {
            val page = LocalZeroToastSources.current?.current ?: LocalZeroGlassBackdrop.current
            CompositionLocalProvider(LocalZeroGlassBackdrop provides page, InsideGlassSurface provides false,
                LocalZeroMenuHost provides null, LocalZeroStripHost provides null) { body(top) }
        }
    }
    val current = rememberUpdatedState(render)
    DisposableEffect(owner) {
        val entry = Portal(current)
        owner.stack.add(entry)
        onDispose { owner.stack.remove(entry) }
    }
}

@Composable
internal fun GlassModal(
    onDismiss: () -> Unit,
    alignment: Alignment = Alignment.Center,
    outside: Boolean = true,
    back: Boolean = true,
    scrim: Float = .48f,
    fullScreen: Boolean = false,
    sheet: Boolean = false,
    anchored: Boolean = false,
    sheetDrag: () -> Float = { 0f },
    content: @Composable BoxScope.() -> Unit,
) = PortalContent { top ->
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val show = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onDismiss)
    val gate = remember { OverlayGate() }
    val exit: (() -> Unit) -> Unit = { after ->
        if (top && gate.begin()) {
            focus.clearFocus(force = true)
            scope.launch {
                try {
                    show.animateTo(0f, spring(if (sheet) .84f else .68f, 455f, .006f))
                    latest()
                    after()
                    // A caller can veto dismissal. Only restore a slot still mounted after disposal.
                    withFrameNanos { }
                    withFrameNanos { }
                    show.animateTo(1f, spring(OverlayPhysics.damping, OverlayPhysics.stiffness))
                } finally { gate.reset() }
            }
        }
    }
    val preview = rememberZeroPredictiveDismiss(top && back) { exit {} }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        if (!gate.closing) show.animateTo(1f, spring(OverlayPhysics.damping, OverlayPhysics.stiffness))
    }
    LaunchedEffect(top) {
        if (top) { focus.clearFocus(); requester.requestFocus() }
    }
    val tap by rememberUpdatedState { if (outside) exit {} }
    Box(Modifier.fillMaxSize().then(if (!top) Modifier.semantics { hideFromAccessibility() } else Modifier)) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = show.value.coerceIn(0f, 1f) * (1f - .18f * preview.value) }
            .background(Color.Black.copy(alpha = scrim)).pointerInput(Unit) { detectTapGestures { tap() } })
        Box(Modifier.fillMaxSize().then(if (fullScreen) Modifier else Modifier.safeDrawingPadding().imePadding().padding(12.dp)),
            contentAlignment = alignment) {
            val motion = remember { ModalMotion(show.asState(), preview) }
            val layer = if (anchored) Modifier else Modifier.graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                val visible = OverlayPhysics.progress(show.value, preview.value)
                alpha = OverlayPhysics.alpha(show.value)
                if (sheet) {
                    translationY = OverlayPhysics.sheetOffset(visible, sheetDrag(), size.height, 64.dp.toPx())
                } else {
                    scaleX = OverlayPhysics.dialogScale(visible)
                    scaleY = scaleX
                    translationY = (1f - visible) * 28.dp.toPx()
                }
            }
            CompositionLocalProvider(LocalModalMotion provides motion, LocalModalExit provides exit) {
                Box(layer.focusRequester(requester).focusProperties { onExit = { cancelFocusChange() } }.focusGroup().focusable()
                    .semantics { dialog() }, content = content)
            }
        }
    }
}

@Composable
internal fun ZeroFullDialog(onDismissRequest: () -> Unit, properties: DialogProperties = DialogProperties(), content: @Composable () -> Unit) {
    GlassModal(onDismissRequest, outside = properties.dismissOnClickOutside, back = properties.dismissOnBackPress, fullScreen = true) { content() }
}

@Composable
internal fun GlassDropdown(
    expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier,
    anchor: Rect? = null, gap: Dp = 6.dp, preferAbove: Boolean = false, fillPanel: Boolean = false,
    scrollPanel: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    var bounds by remember { mutableStateOf<Rect?>(null) }
    if (anchor == null) Spacer(Modifier.size(0.dp).onGloballyPositioned { bounds = it.parentLayoutCoordinates?.boundsInWindow() })
    val rect = anchor ?: bounds ?: return
    GlassModal(onDismissRequest, alignment = Alignment.TopStart, scrim = .32f, anchored = true) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val top = WindowInsets.safeDrawing.getTop(density)
        val left = WindowInsets.safeDrawing.getLeft(density, androidx.compose.ui.platform.LocalLayoutDirection.current)
        val motion = checkNotNull(LocalModalMotion.current)
        val right = rect.center.x > androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width / 2f
        // Expose the final height to the placement policy even while the viewport is tiny.
        val restingHeight = remember { HorizontalAlignmentLine(::maxOf) }
        val sourceWidth = rect.width.roundToInt().coerceAtLeast(1)
        val sourceHeight = rect.height.roundToInt().coerceAtLeast(1)
        Layout(content = {
            ZeroGlassSurface(
                modifier = Modifier.graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    // ContinuousRoundedRectangle clamps to half the short side at the source.
                    shape = ContinuousRoundedRectangle(26.dp)
                    clip = true
                }.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
                shape = ContinuousRoundedRectangle(26.dp), role = GlassRole.Panel, castShadow = true,
            ) {
                val width = if (fillPanel) Modifier.fillMaxWidth() else Modifier.width(IntrinsicSize.Max)
                val viewport = if (scrollPanel) width.verticalScroll(rememberScrollState()) else width
                Box(Modifier.layout { measurable, limits ->
                    // Measure once at the destination width. Only the glass's real viewport
                    // changes; text, sliders and touch targets never inherit a scale matrix.
                    val body = measurable.measure(limits.copy(minWidth = 0, minHeight = 0))
                    val p = OverlayPhysics.progress(motion.enter.value, motion.back.value)
                    val w = limits.constrainWidth(OverlayPhysics.extent(sourceWidth, body.width, p, true))
                    val h = limits.constrainHeight(OverlayPhysics.extent(sourceHeight, body.height, p, false))
                    layout(w, h, mapOf(restingHeight to body.height)) {
                        val x = if (right) w - body.width else 0
                        val y = if (preferAbove) h - body.height else 0
                        body.placeWithLayer(x, y) {
                            alpha = OverlayPhysics.reveal(p)
                            translationY = (if (preferAbove) 1f else -1f) * (1f - p) * 12.dp.toPx()
                        }
                    }
                }.widthIn(min = 156.dp, max = 344.dp).then(modifier)) {
                    Column(viewport.padding(10.dp), content = content)
                }
            }
        }) { nodes, limits ->
            val panel = nodes.single().measure(limits.copy(minWidth = 0, minHeight = 0))
            val pad = 12.dp.roundToPx()
            val p = OverlayPhysics.progress(motion.enter.value, motion.back.value)
            val room = limits.maxHeight - (rect.bottom.roundToInt() - top - pad + gap.roundToPx())
            val finalHeight = panel[restingHeight].takeUnless { it == AlignmentLine.Unspecified } ?: panel.height
            val up = preferAbove || (finalHeight > room && rect.top - top - pad > room)
            val separation = ((sourceHeight + gap.toPx()) * p).roundToInt()
            val y = (if (up) rect.bottom.roundToInt() - panel.height - separation
                else rect.top.roundToInt() + separation) - top - pad
            val x = (if (right) rect.right.roundToInt() - panel.width else rect.left.roundToInt()) - pad - left
            layout(limits.maxWidth, limits.maxHeight) {
                panel.place(x.coerceIn(0, (limits.maxWidth - panel.width).coerceAtLeast(0)),
                    y.coerceIn(0, (limits.maxHeight - panel.height).coerceAtLeast(0)))
            }
        }
    }
}

@Composable internal fun hasNoticeLayer() = LocalLayers.current != null

/** Coordinates the scrollable list and the whole pane in the same coordinate space. */
@Composable
internal fun MessageActionPane(onDismiss: () -> Unit, content: @Composable ColumnScope.(() -> Unit) -> Unit) {
    var raw by remember { mutableFloatStateOf(0f) }
    GlassModal(onDismiss, alignment = Alignment.BottomCenter, sheet = true, sheetDrag = { raw }, scrim = .46f) {
        val exit = checkNotNull(LocalModalExit.current)
        val dismiss by rememberUpdatedState { exit {} }
        val scope = rememberCoroutineScope()
        val density = LocalDensity.current.density
        var height by remember { mutableIntStateOf(0) }
        var rebound by remember { mutableStateOf<Job?>(null) }
        fun move(delta: Float) {
            rebound?.cancel()
            raw += delta
        }
        fun settle(velocity: Float) {
            if (OverlayPhysics.dismiss(raw, height.toFloat(), velocity, density)) {
                dismiss()
            } else {
                rebound?.cancel()
                rebound = scope.launch {
                    androidx.compose.animation.core.animate(raw, 0f, velocity.coerceIn(-1400f, 1400f),
                        spring(.62f, 380f)) { value, _ -> raw = value }
                }
            }
        }
        val connection = remember(density) { object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || raw <= 0 || available.y >= 0) return Offset.Zero
                val delta = maxOf(-raw, available.y)
                move(delta)
                return Offset(0f, delta)
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                move(available.y)
                return Offset(0f, available.y)
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (raw == 0f) return Velocity.Zero
                settle(available.y)
                return Velocity(0f, available.y)
            }
        } }
        ZeroGlassSurface(Modifier.widthIn(max = 640.dp).fillMaxWidth().onSizeChanged { height = it.height }
            .nestedScroll(connection), shape = ContinuousRoundedRectangle(30.dp), role = GlassRole.Sheet) {
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(38.dp).draggable(rememberDraggableState { move(it) },
                    Orientation.Vertical, onDragStopped = { settle(it) }), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(38.dp, 4.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .36f),
                        ContinuousRoundedRectangle(2.dp)))
                }
                content { dismiss() }
            }
        }
    }
}
