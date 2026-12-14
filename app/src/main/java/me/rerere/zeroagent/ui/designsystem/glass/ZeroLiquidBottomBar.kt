package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroAccentBlue
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

@Immutable
data class ZeroLiquidNavItem(val label: String, val icon: ImageVector)

internal const val ZeroDockLensTag = "zero-dock-lens"

private val CapsuleHeight = 60.dp
private val DockHeight = 82.dp
private val DockSettle = spring<Float>(dampingRatio = .62f, stiffness = 360f)

internal fun zeroDockJellySpeed(velocityDpPerSecond: Float): Float =
    if (velocityDpPerSecond.isFinite()) (velocityDpPerSecond / 2_000f).coerceIn(-1f, 1f) else 0f

internal fun zeroDockJellyWidth(speed: Float) = 1f + .12f * abs(speed.coerceIn(-1f, 1f))
internal fun zeroDockJellyHeight(speed: Float) = 1f / kotlin.math.sqrt(zeroDockJellyWidth(speed))

internal fun dockPosition(raw: Float, last: Int): Float = raw.coerceIn(0f, last.toFloat())

internal fun filteredDockSpeed(previous: Float, next: Float, elapsedMillis: Long): Float {
    val weight = 1f - kotlin.math.exp(-elapsedMillis.coerceIn(1L, 120L) / 32f)
    return (previous + (next - previous) * weight).coerceIn(-1f, 1f)
}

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
    pagerState: PagerState? = null,
) {
    if (items.isEmpty()) return
    val colors = ZeroTheme.colors
    val view = LocalView.current
    val focus = remember { FocusRequester() }
    val closeLabel = stringResource(android.R.string.cancel)
    val searchLabel = stringResource(R.string.agent_hub_search)
    val searchDescription = stringResource(R.string.accessibility_search)
    val dockItems = remember(items, searchDescription) { items + ZeroLiquidNavItem(searchDescription, ZeroIcons.Search) }
    val morph = animateFloatAsState(if (searching) 1f else 0f, spring(.84f, 360f), label = "Dock search morph")
    val activate: (Int) -> Unit = { index ->
        if (index == items.size) onSearchToggle() else onSelect(index)
    }
    Box(
        modifier.fillMaxWidth().navigationBarsPadding().imePadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp).height(DockHeight),
    ) {
        ZeroDockTabs(dockItems, selectedIndex, pagerState, activate, searching, morph) {
            Row(Modifier.fillMaxSize().padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                LaunchedEffect(searching) { if (searching) focus.requestFocus() }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    enabled = searching,
                    singleLine = true,
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(ZeroAccentBlue),
                    decorationBox = { input ->
                        Box {
                            if (query.isEmpty()) Text(searchLabel, color = colors.textSecondary)
                            input()
                        }
                    },
                )
                ZeroGlassSurface(
                    Modifier.size(48.dp).clickable(
                        interactionSource = null, indication = null, enabled = searching, role = Role.Button,
                    ) {
                        view.zeroHaptic(ZeroHaptic.SoftImpact)
                        onSearchToggle()
                    },
                    shape = CircleShape,
                    role = GlassRole.Button,
                ) {
                    Icon(ZeroIcons.Close, closeLabel, tint = colors.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun ZeroDockTabs(
    items: List<ZeroLiquidNavItem>,
    selectedIndex: Int,
    pagerState: PagerState?,
    onSelect: (Int) -> Unit,
    searching: Boolean,
    morph: State<Float>,
    searchContent: @Composable () -> Unit,
) {
    val interactive = !searching
    val colors = ZeroTheme.colors
    val glassEnabled = LocalZeroGlassSettings.current.enabled
    val view = LocalView.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (isRtl) -1f else 1f
    val select by rememberUpdatedState(onSelect)
    val selected = selectedIndex.coerceIn(0, items.lastIndex - 1)
    val currentSelection by rememberUpdatedState(selected)
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    // Search is an action outside the pager. Only its extra reach springs back independently.
    // A standalone dock uses the same value for its entire range.
    val extra = remember(pagerState) { mutableFloatStateOf(if (pagerState == null) selected.toFloat() else 0f) }
    LaunchedEffect(pagerState, selected, dragging) {
        val target = if (pagerState == null) selected.toFloat() else 0f
        if (!dragging && extra.floatValue != target) {
            animate(extra.floatValue, target, animationSpec = DockSettle) { value, _ -> extra.floatValue = value }
        }
    }
    val active = glassEnabled && (pressed || pagerState?.isScrollInProgress == true)
    val lift = animateFloatAsState(
        if (active) 1f else 0f, if (active) spring(.72f, 600f) else spring(1f, 480f), label = "Dock lens lift",
    )
    // A tab owns taps. Only claim a horizontal scrub after slop, so a tap never teleports
    // the lens to the down coordinate before the pager's spring has started.
    val touch = Modifier.pointerInput(items.size, isRtl, interactive, pagerState) {
        if (!interactive) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val width = size.width.toFloat().coerceAtLeast(1f)
            val cell = width / items.size
            fun logicalX(x: Float) = if (isRtl) width - x else x
            fun index(x: Float) = floor(logicalX(x) / cell).toInt().coerceIn(items.indices)
            val origin = currentSelection
            var candidate = index(down.position.x)
            var released = false
            var frames: Channel<Float>? = null
            pressed = true
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                    if (!change.pressed) {
                        if (dragging) {
                            change.consume()
                            released = true
                            select(index(change.position.x))
                        }
                        break
                    }
                    val displacement = change.position - down.position
                    if (!dragging) {
                        if (abs(displacement.y) > viewConfiguration.touchSlop &&
                            abs(displacement.y) > abs(displacement.x)) break
                        if (abs(displacement.x) < viewConfiguration.touchSlop) continue
                        dragging = true
                        if (pagerState != null) {
                            // One scroll session keeps settledPage stable while the finger crosses cells.
                            val positions = Channel<Float>(Channel.CONFLATED)
                            frames = positions
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                with(pagerState) {
                                    scroll {
                                        for (position in positions) {
                                            val layout = layoutInfo
                                            val first = layout.visiblePagesInfo.firstOrNull() ?: continue
                                            updateTargetPage(position.roundToInt())
                                            val stride = layout.pageSize + layout.pageSpacing
                                            scrollBy((position - first.index) * stride + first.offset)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    change.consume()
                    val next = index(change.position.x)
                    if (candidate != next) view.zeroHaptic(ZeroHaptic.SelectionTick)
                    candidate = next
                    val position = dockPosition(logicalX(change.position.x) / cell - .5f, items.lastIndex)
                    if (pagerState == null) {
                        extra.floatValue = position
                    } else {
                        val destination = position.coerceAtMost((pagerState.pageCount - 1).toFloat())
                        extra.floatValue = position - destination
                        frames?.trySend(destination)
                    }
                }
            } finally {
                frames?.close()
                if (dragging && !released && pagerState != null) {
                    scope.launch { pagerState.animateScrollToPage(origin, animationSpec = DockSettle) }
                }
                dragging = false
                pressed = false
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cellPx = constraints.maxWidth.toFloat() / items.size
        val dockHeightPx = constraints.maxHeight.toFloat()
        val velocity = rememberDockVelocity(pagerState, extra, maxWidth.value / items.size, active)
        // Export only the filtered dock face, before adding any labels or the moving lens.
        val face = rememberLayerBackdrop()
        ZeroGlassSurface(
            Modifier.align(Alignment.Center).fillMaxWidth().height(CapsuleHeight),
            role = GlassRole.Dock, exportedBackdrop = face,
        ) {}
        ZeroControlLayer(
            modifier = Modifier.fillMaxSize(),
            includePage = true,
            splitPortal = true,
            controlFace = face,
            sampledContent = {
                AnimatedVisibility(
                    visible = !searching,
                    enter = fadeIn(spring(1f, 480f)),
                    exit = fadeOut(spring(1f, 550f)),
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth().height(CapsuleHeight).graphicsLayer {
                        val progress = morph.value.coerceIn(0f, 1f)
                        translationX = -12.dp.toPx() * direction * progress
                        scaleX = 1f - .04f * progress
                    },
                ) {
                    Box(
                        Modifier.fillMaxSize()
                            .then(if (interactive) Modifier.selectableGroup().then(touch) else Modifier.clearAndSetSemantics {}),
                    ) {
                        DockCells {
                            items.forEachIndexed { index, item ->
                                val isSelected = index == selected
                                val tint = if (isSelected) colors.accentOlive else colors.textPrimary
                                val click = {
                                    view.zeroHaptic(ZeroHaptic.SelectionTick)
                                    select(index)
                                }
                                val action = when {
                                    !interactive -> Modifier
                                    index == items.lastIndex -> Modifier.clickable(
                                        interactionSource = null, indication = null, role = Role.Button, onClick = click,
                                    )
                                    else -> Modifier.selectable(
                                        selected = isSelected, interactionSource = null, indication = null,
                                        role = Role.Tab, onClick = click,
                                    )
                                }
                                Column(
                                    action.semantics { contentDescription = item.label },
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(item.icon, null, modifier = Modifier.size(23.dp), tint = tint)
                                    Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            },
            overlayContent = {
                AnimatedVisibility(
                    visible = searching,
                    enter = fadeIn(spring(1f, 410f)),
                    exit = fadeOut(spring(1f, 530f)),
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth().height(CapsuleHeight).graphicsLayer {
                        translationX = 14.dp.toPx() * direction * (1f - morph.value.coerceIn(0f, 1f))
                    },
                ) { searchContent() }
                if (!searching && glassEnabled) {
                    DockLens(cellPx, dockHeightPx, items.size, pagerState, extra, lift, velocity, direction)
                }
            },
        )
    }
}

// Like shayann07's GlassTabBar, derive every slot from the same physical coordinate system.
// Round only the shared boundaries, so remainder pixels never accumulate across the row.
@Composable
private fun DockCells(content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val step = constraints.maxWidth.toFloat() / measurables.size
        val children = measurables.mapIndexed { index, measurable ->
            val width = ((index + 1) * step).roundToInt() - (index * step).roundToInt()
            measurable.measure(Constraints.fixed(width, constraints.maxHeight))
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            children.forEachIndexed { index, child -> child.placeRelative((index * step).roundToInt(), 0) }
        }
    }
}

// Adapted from Glasmio NavigationTabMotion. Measure the actual travel in dp/s so a swipe,
// a fling and a programmatic spring all flex the same way, independently of device density.
// Page layout is used for velocity only. It never drives the centre of the lens.
@Composable
private fun rememberDockVelocity(
    pagerState: PagerState?,
    extra: FloatState,
    cellDp: Float,
    active: Boolean,
): FloatState {
    val speed = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(pagerState, extra, cellDp, active) {
        if (!active) {
            if (speed.floatValue != 0f) animate(speed.floatValue, 0f, animationSpec = DockSettle) { value, _ ->
                speed.floatValue = value
            }
            return@LaunchedEffect
        }
        fun position(): Float {
            if (pagerState == null) return extra.floatValue
            val layout = pagerState.layoutInfo
            val first = layout.visiblePagesInfo.firstOrNull() ?: return pagerState.settledPage.toFloat()
            return first.index + extra.floatValue - first.offset.toFloat() / (layout.pageSize + layout.pageSpacing).coerceAtLeast(1)
        }
        var previous = position()
        snapshotFlow { position() }.collect { changed ->
            if (changed == previous) return@collect
            var lastFrame = 0L
            do {
                withFrameNanos { now ->
                    val elapsed = if (lastFrame == 0L) 16L else ((now - lastFrame) / 1_000_000L).coerceAtLeast(1L)
                    val next = position()
                    val velocity = (next - previous) * cellDp * 1000f / elapsed
                    speed.floatValue = filteredDockSpeed(speed.floatValue, zeroDockJellySpeed(velocity), elapsed)
                    previous = next
                    lastFrame = now
                }
            } while (abs(speed.floatValue) > .001f)
            speed.floatValue = 0f
        }
    }
    return speed
}

@Composable
private fun BoxScope.DockLens(
    cellPx: Float,
    dockHeightPx: Float,
    cellCount: Int,
    pagerState: PagerState?,
    extra: FloatState,
    lift: State<Float>,
    speed: FloatState,
    direction: Float,
) {
    // AndroidLiquidGlass LiquidBottomTabs / GlasmioTabBar: place one measured lens by
    // its centre in the graphics layer. Its extent and its motion are independent.
    val modifier = Modifier.align(Alignment.TopStart).fillMaxWidth(1f / cellCount).height(70.dp)
        .graphicsLayer {
            val position = if (pagerState != null) {
                pagerState.currentPage + pagerState.currentPageOffsetFraction + extra.floatValue
            } else extra.floatValue
            val centerPx = cellPx * (dockPosition(position, cellCount - 1) + .5f)
            translationX = direction * (centerPx - size.width * .5f)
            translationY = (dockHeightPx - size.height) * .5f
            val pressure = lift.value.coerceIn(0f, 1f)
            val velocity = speed.floatValue
            val width = (cellPx - 8.dp.toPx() * (1f - pressure)) * zeroDockJellyWidth(velocity)
            val edge = minOf(centerPx, cellPx * cellCount - centerPx)
            scaleX = width.coerceIn(1f, (2f * edge).coerceAtLeast(1f)) / size.width.coerceAtLeast(1f)
            scaleY = (52.dp.toPx() + 18.dp.toPx() * pressure) * zeroDockJellyHeight(velocity) /
                size.height.coerceAtLeast(1f)
            clip = false
        }.testTag(ZeroDockLensTag)
    ZeroGlassSurface(modifier, lensScale = 1f, role = GlassRole.DockLens) {}
}
