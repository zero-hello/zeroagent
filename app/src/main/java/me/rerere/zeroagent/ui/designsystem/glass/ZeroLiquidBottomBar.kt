package me.rerere.zeroagent.ui.designsystem.glass

import android.os.SystemClock
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroAccentBlue
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic
import kotlinx.coroutines.delay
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
        ZeroDockTabs(dockItems, selectedIndex, activate, searching, searchDescription, morph) {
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
                ZeroGlassSurface(Modifier.size(46.dp), shape = CircleShape, role = GlassRole.Button) {
                    IconButton(onClick = {
                        view.zeroHaptic(ZeroHaptic.SoftImpact)
                        onSearchToggle()
                    }, enabled = searching) {
                        Icon(ZeroIcons.Close, closeLabel, tint = colors.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ZeroDockTabs(
    items: List<ZeroLiquidNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    searching: Boolean,
    searchDescription: String,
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
    var pressedIndex by remember { mutableIntStateOf(-1) }
    val position = remember { mutableFloatStateOf(selected.toFloat()) }
    val dragging = pressedIndex >= 0
    LaunchedEffect(dragging, selected) {
        if (!dragging) animate(position.floatValue, selected.toFloat(), animationSpec = DockSettle) { value, _ ->
            if (pressedIndex < 0) position.floatValue = value
        }
    }
    val lift = animateFloatAsState(if (glassEnabled && dragging) 1f else 0f, if (dragging) spring(.72f, 600f) else DockSettle, label = "Dock lens lift")
    var lastMotionTime by remember { mutableLongStateOf(0L) }
    var velocity by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(dragging, velocity != 0f) {
        while (dragging && velocity != 0f) {
            val untilRelaxed = 80L - (SystemClock.uptimeMillis() - lastMotionTime)
            if (untilRelaxed > 0L) delay(untilRelaxed) else velocity = 0f
        }
    }
    val jelly = animateFloatAsState(velocity, DockSettle, label = "Dock lens jelly")
    // The child buttons still own taps. The parent claims horizontal drags only after touch slop.
    val touch = Modifier.pointerInput(items.size, isRtl, interactive) {
        if (!interactive) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val width = size.width.toFloat().coerceAtLeast(1f)
            val cell = width / items.size
            fun logicalX(x: Float) = if (isRtl) width - x else x
            fun index(x: Float) = floor(logicalX(x) / cell).toInt().coerceIn(items.indices)
            val velocityTracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
            var dragging = false
            var candidate = index(down.position.x)
            pressedIndex = candidate
            position.floatValue = candidate.toFloat()
            lastMotionTime = SystemClock.uptimeMillis()
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                    if (!change.pressed) {
                        if (dragging) {
                            change.consume()
                            select(index(change.position.x))
                        }
                        break
                    }
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    val displacement = change.position - down.position
                    if (!dragging) {
                        if (abs(displacement.y) > viewConfiguration.touchSlop &&
                            abs(displacement.y) > abs(displacement.x)) break
                        if (abs(displacement.x) < viewConfiguration.touchSlop) continue
                        dragging = true
                    }
                    change.consume()
                    val now = SystemClock.uptimeMillis()
                    velocity = filteredDockSpeed(velocity, zeroDockJellySpeed(velocityTracker.calculateVelocity().x / density), now - lastMotionTime)
                    lastMotionTime = now
                    val next = index(change.position.x)
                    if (candidate != next) view.zeroHaptic(ZeroHaptic.SelectionTick)
                    candidate = next
                    pressedIndex = next
                    position.floatValue = dockPosition(logicalX(change.position.x) / cell - .5f, items.lastIndex)
                }
            } finally {
                pressedIndex = -1
                velocity = 0f
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cell = maxWidth / items.size
        // Export only the filtered dock face, before adding any labels or the moving lens.
        val face = rememberLayerBackdrop()
        ZeroGlassSurface(
            Modifier.align(Alignment.Center).fillMaxWidth().height(CapsuleHeight),
            role = GlassRole.Dock, exportedBackdrop = face,
        ) {}
        Box(
            Modifier.align(Alignment.CenterStart)
                .offset { IntOffset((cell.toPx() * dockPosition(position.value, items.lastIndex)).roundToInt(), 0) }
                .width(cell).height(52.dp).padding(horizontal = 4.dp).graphicsLayer {
                    alpha = (1f - lift.value.coerceIn(0f, 1f)) * (1f - morph.value.coerceIn(0f, 1f))
                }.background(colors.textPrimary.copy(alpha = .085f), CircleShape),
        )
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
                        Row(Modifier.fillMaxSize()) {
                            items.forEachIndexed { index, item ->
                                val tint = if (index == (if (dragging) pressedIndex else selected)) colors.accentOlive else colors.textPrimary
                                val description = if (index == items.lastIndex) searchDescription else item.label
                                Column(
                                    Modifier.weight(1f).fillMaxHeight().then(if (!interactive) Modifier else
                                        Modifier.selectable(index == selected, role = if (index == items.lastIndex) Role.Button else Role.Tab) {
                                            view.zeroHaptic(ZeroHaptic.SelectionTick)
                                            select(index)
                                        }.semantics { contentDescription = description }),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(item.icon, null, modifier = Modifier.size(23.dp), tint = tint)
                                    Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint)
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
                if (!searching) DockLens(cell, items.size, position, lift, jelly, direction)
            },
        )
    }
}

@Composable
private fun BoxScope.DockLens(
    cell: Dp,
    cellCount: Int,
    position: State<Float>,
    lift: State<Float>,
    jelly: State<Float>,
    direction: Float,
) {
    val expansion = lift.value.coerceIn(0f, 1f)
    if (expansion <= .005f) return
    val speed = jelly.value.coerceIn(-1f, 1f)
    val cellIndex = dockPosition(position.value, cellCount - 1)
    val width = (((cell - 8.dp) + 8.dp * expansion) * zeroDockJellyWidth(speed))
        .coerceIn(1.dp, (cell * (2f * minOf(cellIndex + .5f, cellCount - cellIndex - .5f))).coerceAtLeast(1.dp))
    val height = (52.dp + 18.dp * expansion) * zeroDockJellyHeight(speed)
    fun left(cellPx: Float, renderedWidth: Int) = cellPx * (cellIndex + .5f) - renderedWidth * .5f
    val modifier = Modifier.align(Alignment.CenterStart).offset {
        IntOffset(left(cell.toPx(), width.roundToPx()).roundToInt(), 0)
    }.width(width).height(height).testTag(ZeroDockLensTag).graphicsLayer {
        val unrounded = left(cell.toPx(), size.width.roundToInt())
        translationX = direction * (unrounded - unrounded.roundToInt())
        rotationZ = speed * 1.4f
        alpha = (lift.value * 3.8f).coerceIn(0f, 1f)
        clip = false
    }
    ZeroGlassSurface(modifier, lensScale = expansion, role = GlassRole.DockLens) {}
}
