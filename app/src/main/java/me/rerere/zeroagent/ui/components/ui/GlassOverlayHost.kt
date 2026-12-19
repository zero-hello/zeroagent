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

private class Portal(val body: State<@Composable (Boolean) -> Unit>)
private class Layers { val stack = mutableStateListOf<Portal>() }
private val LocalLayers = staticCompositionLocalOf<Layers?> { null }
internal fun <T> handlesBack(stack: List<T>, entry: T) = stack.lastOrNull() === entry

/** One overlay owner per activity. Route locals (navigation, lifecycle, theme) travel with the slot. */
@Composable
internal fun GlassOverlayHost(content: @Composable () -> Unit) {
    if (LocalLayers.current != null) return content()
    val layers = remember { Layers() }
    CompositionLocalProvider(LocalLayers provides layers, LocalNoticeState provides remember { ToasterState() }) {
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
    content: @Composable BoxScope.() -> Unit,
) = PortalContent { top ->
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val show = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onDismiss)
    var closing by remember { mutableStateOf(false) }
    fun close() {
        if (!top || closing) return
        closing = true
        scope.launch {
            show.animateTo(0f, spring(.94f, 840f))
            latest()
            closing = false
            show.animateTo(1f, spring(.85f, 600f))
        }
    }
    val preview = rememberZeroPredictiveDismiss(top) { if (back) close() }
    LaunchedEffect(Unit) { show.animateTo(1f, spring(.82f, 570f)) }
    LaunchedEffect(top) {
        if (top) { focus.clearFocus(); requester.requestFocus() }
    }
    val tap by rememberUpdatedState { if (outside) close() }
    Box(Modifier.fillMaxSize().then(if (!top) Modifier.semantics { hideFromAccessibility() } else Modifier)) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = show.value.coerceIn(0f, 1f) * (1f - preview.value) }
            .background(Color.Black.copy(alpha = scrim)).pointerInput(Unit) { detectTapGestures { tap() } })
        Box(Modifier.fillMaxSize().then(if (fullScreen) Modifier else Modifier.safeDrawingPadding().imePadding().padding(12.dp)),
            contentAlignment = alignment) {
            Box(Modifier.graphicsLayer {
                val visible = show.value * (1f - preview.value * .28f)
                alpha = visible.coerceIn(0f, 1f)
                scaleX = .94f + .06f * visible
                scaleY = scaleX
                if (sheet) translationY = size.height * .18f * (1f - visible)
            }.focusRequester(requester).focusProperties { onExit = { cancelFocusChange() } }.focusGroup().focusable()
                .semantics { dialog() },
                content = content)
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
    GlassModal(onDismissRequest, alignment = Alignment.TopStart, scrim = .32f) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val top = WindowInsets.safeDrawing.getTop(density)
        val left = WindowInsets.safeDrawing.getLeft(density, androidx.compose.ui.platform.LocalLayoutDirection.current)
        Layout(content = {
            ZeroGlassSurface(Modifier.widthIn(min = 156.dp, max = 344.dp).then(modifier).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
                shape = ContinuousRoundedRectangle(26.dp), role = GlassRole.Panel, castShadow = true) {
                val width = if (fillPanel) Modifier.fillMaxWidth() else Modifier.width(IntrinsicSize.Max)
                val viewport = if (scrollPanel) width.verticalScroll(rememberScrollState()) else width
                Column(viewport.padding(10.dp), content = content)
            }
        }) { nodes, limits ->
            val panel = nodes.single().measure(limits.copy(minWidth = 0, minHeight = 0))
            val pad = 12.dp.roundToPx()
            val below = rect.bottom.toInt() - top - pad + gap.roundToPx()
            val above = rect.top.toInt() - top - pad - gap.roundToPx() - panel.height
            val y = if (preferAbove || (below + panel.height > limits.maxHeight && above >= 0)) above else below
            val x = (if (rect.center.x > limits.maxWidth / 2f) rect.right.toInt() - panel.width else rect.left.toInt()) - pad - left
            layout(limits.maxWidth, limits.maxHeight) {
                panel.place(x.coerceIn(0, (limits.maxWidth - panel.width).coerceAtLeast(0)),
                    y.coerceIn(0, (limits.maxHeight - panel.height).coerceAtLeast(0)))
            }
        }
    }
}

@Composable internal fun hasNoticeLayer() = LocalLayers.current != null
