package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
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
    val dockItems = remember(items, searchLabel) { items + ZeroLiquidNavItem(searchLabel, ZeroIcons.Search) }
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
    val pageBackdrop = LocalZeroGlassBackdrop.current
    val view = LocalView.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (isRtl) -1f else 1f
    val select by rememberUpdatedState(onSelect)
    val selected = selectedIndex.coerceIn(0, items.lastIndex - 1)
    var pressedIndex by remember { mutableIntStateOf(-1) }
    var fingerPosition by remember { mutableFloatStateOf(Float.NaN) }
    val target = if (fingerPosition.isFinite()) fingerPosition else selected.toFloat()
    val position = animateFloatAsState(target, spring(.82f, 660f), label = "Dock lens position")
    val lift = animateFloatAsState(if (glassEnabled && pressedIndex >= 0) 1f else 0f,
        spring(.72f, 620f), label = "Dock lens lift")
    // The child buttons still own taps. The parent claims horizontal drags only after touch slop.
    val touch = Modifier.pointerInput(items.size, isRtl, interactive) {
        if (!interactive) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val width = size.width.toFloat().coerceAtLeast(1f)
            val cell = width / items.size
            fun logicalX(x: Float) = if (isRtl) width - x else x
            fun index(x: Float) = floor(logicalX(x) / cell).toInt().coerceIn(items.indices)
            var dragging = false
            var candidate = index(down.position.x)
            pressedIndex = candidate
            fingerPosition = candidate.toFloat()
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                    if (!change.pressed) {
                        if (dragging) {
                            change.consume()
                            select(candidate)
                        }
                        break
                    }
                    val displacement = change.position - down.position
                    if (!dragging) {
                        if (abs(displacement.y) > viewConfiguration.touchSlop &&
                            abs(displacement.y) > abs(displacement.x)) break
                        if (abs(displacement.x) < viewConfiguration.touchSlop) continue
                        dragging = true
                    }
                    change.consume()
                    val x = logicalX(change.position.x)
                    val next = index(change.position.x)
                    if (candidate != next) view.zeroHaptic(ZeroHaptic.SelectionTick)
                    candidate = next
                    pressedIndex = next
                    fingerPosition = (x / cell - .5f).coerceIn(-.06f, items.lastIndex + .16f)
                }
            } finally {
                pressedIndex = -1
                fingerPosition = Float.NaN
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cell = maxWidth / items.size
        ZeroGlassHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                // Reuse the page recording as a full dock-sized plane. The lens samples this plane
                // with the capsule and glyphs composited on top, including outside the capsule rim.
                if (pageBackdrop != null && view.isHardwareAccelerated) {
                    Box(
                        Modifier.matchParentSize().background(colors.background).drawPlainBackdrop(
                            backdrop = pageBackdrop,
                            shape = { RectangleShape },
                            effects = {},
                        ),
                    )
                }
                ZeroGlassSurface(Modifier.align(Alignment.Center).fillMaxWidth().height(CapsuleHeight)) {}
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
                        Box(
                            Modifier.align(Alignment.CenterStart)
                                .offset { IntOffset((cell.toPx() * position.value).roundToInt(), 0) }
                                .width(cell).height(50.dp).padding(horizontal = 4.dp).graphicsLayer {
                                    alpha = 1f - lift.value.coerceIn(0f, 1f)
                                }.background(colors.textPrimary.copy(alpha = .085f), CircleShape),
                        )
                        Row(Modifier.fillMaxSize()) {
                            items.forEachIndexed { index, item ->
                                val tint = if (index == (pressedIndex.takeIf { it >= 0 } ?: selected)) colors.accentOlive
                                else colors.textPrimary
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
                AnimatedVisibility(
                    visible = searching,
                    enter = fadeIn(spring(1f, 410f)),
                    exit = fadeOut(spring(1f, 530f)),
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth().height(CapsuleHeight).graphicsLayer {
                        translationX = 14.dp.toPx() * direction * (1f - morph.value.coerceIn(0f, 1f))
                    },
                ) { searchContent() }
            },
            overlayContent = {
                if (!searching) DockLens(cell, position, lift)
            },
        )
    }
}

@Composable
private fun BoxScope.DockLens(
    cell: Dp,
    position: State<Float>,
    lift: State<Float>,
) {
    val expansion = lift.value.coerceIn(0f, 1.06f)
    if (expansion <= .005f) return
    // Layout coordinates, rather than an outer scale transform, locate the live sample beneath the lens.
    val width = cell * (.92f + .18f * expansion)
    val modifier = Modifier.align(Alignment.CenterStart).offset {
        IntOffset((cell.toPx() * position.value + (cell - width).toPx() * .5f).roundToInt(), 0)
    }.width(width).height(50.dp + 26.dp * expansion).testTag(ZeroDockLensTag).graphicsLayer {
        alpha = (lift.value * 2.8f).coerceIn(0f, 1f)
    }
    ZeroGlassSurface(modifier, lensScale = expansion, clearLens = true) {}
}
