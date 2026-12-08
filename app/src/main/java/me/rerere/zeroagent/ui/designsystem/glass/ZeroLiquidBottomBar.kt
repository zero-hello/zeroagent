package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Path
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
private val DockHeight = 78.dp
private val DockGap = 8.dp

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
    val preferences = LocalZeroGlassSettings.current
    val view = LocalView.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (isRtl) -1f else 1f
    val focus = remember { FocusRequester() }
    val searchInteraction = remember { MutableInteractionSource() }
    val searchPressed by searchInteraction.collectIsPressedAsState()
    var dragContact by remember { mutableFloatStateOf(0f) }
    val morph = animateFloatAsState(if (searching) 1f else 0f, spring(.84f, 360f), label = "Dock search morph")
    val ballPress = animateFloatAsState(if (searchPressed) 1f else 0f, spring(.78f, 520f), label = "Search ball press")
    val dragBridge = animateFloatAsState(dragContact, spring(.86f, 660f), label = "Dock drag contact")
    val bridgeTint = colors.surfaceElevated
    val bridgeStroke = colors.textPrimary
    val bar = modifier.fillMaxWidth().navigationBarsPadding().imePadding()
        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
    Row(
        if (!preferences.enabled) bar else bar.drawWithCache {
            val ballEdge = if (isRtl) CapsuleHeight.toPx() else size.width - CapsuleHeight.toPx()
            val centerY = size.height / 2f
            val gap = DockGap.toPx()
            val shoulder = 12.dp.toPx()
            val neck = Path()
            onDrawBehind {
                val progress = morph.value.coerceIn(0f, 1f)
                val morphContact = 4f * progress * (1f - progress)
                val strength = maxOf(ballPress.value, dragBridge.value, morphContact).coerceIn(0f, 1f)
                if (strength < .02f) return@onDrawBehind
                val left = ballEdge - (gap + shoulder) * direction
                val right = ballEdge + shoulder * direction
                val center = (left + right) * .5f
                val radius = 20.dp.toPx() * strength
                val pinch = radius * (.12f + .55f * strength)
                neck.reset()
                neck.moveTo(left, centerY - radius)
                neck.cubicTo(center, centerY - pinch, center, centerY - pinch, right, centerY - radius)
                neck.lineTo(right, centerY + radius)
                neck.cubicTo(center, centerY + pinch, center, centerY + pinch, left, centerY + radius)
                neck.close()
                drawPath(neck, bridgeTint.copy(alpha = .9f * strength))
                drawPath(neck, bridgeStroke.copy(alpha = .16f * strength),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val dockRow = this
        Box(Modifier.weight(1f).height(DockHeight)) {
            ZeroGlassSurface(Modifier.align(Alignment.Center).fillMaxWidth().height(CapsuleHeight)) {}
            dockRow.AnimatedVisibility(
                visible = !searching,
                enter = fadeIn(spring(1f, 480f)),
                exit = fadeOut(spring(1f, 550f)),
                modifier = Modifier.align(Alignment.Center).fillMaxSize().graphicsLayer {
                    val progress = morph.value.coerceIn(0f, 1f)
                    translationX = -12.dp.toPx() * direction * progress
                    scaleX = 1f - .08f * progress
                },
            ) {
                ZeroDockTabs(items, selectedIndex, onSelect, !searching, onContact = { dragContact = it })
            }
            dockRow.AnimatedVisibility(
                visible = searching,
                enter = fadeIn(spring(1f, 410f)),
                exit = fadeOut(spring(1f, 530f)),
                modifier = Modifier.align(Alignment.Center).fillMaxWidth().height(CapsuleHeight).graphicsLayer {
                    translationX = 14.dp.toPx() * direction * (1f - morph.value.coerceIn(0f, 1f))
                },
            ) {
                LaunchedEffect(searching) { if (searching) focus.requestFocus() }
                val label = stringResource(R.string.agent_hub_search)
                Box(Modifier.fillMaxSize().padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        enabled = searching,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(ZeroAccentBlue),
                        decorationBox = { input ->
                            Box {
                                if (query.isEmpty()) Text(label, color = colors.textSecondary)
                                input()
                            }
                        },
                    )
                }
            }
        }
        Spacer(Modifier.width(DockGap))
        ZeroGlassSurface(Modifier.size(CapsuleHeight).graphicsLayer {
            val press = ballPress.value.coerceIn(0f, 1f)
            scaleX = 1f + .10f * press
            scaleY = 1f - .07f * press
        }) {
            IconButton(
                onClick = {
                    view.zeroHaptic(ZeroHaptic.SoftImpact)
                    onSearchToggle()
                },
                modifier = Modifier.fillMaxSize(),
                interactionSource = searchInteraction,
            ) {
                Icon(
                    if (searching) ZeroIcons.Close else ZeroIcons.Search,
                    stringResource(if (searching) android.R.string.cancel else R.string.accessibility_search),
                    modifier = Modifier.graphicsLayer { rotationZ = -18f * morph.value.coerceIn(0f, 1f) *
                        (1f - morph.value.coerceIn(0f, 1f)) },
                    tint = colors.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun ZeroDockTabs(
    items: List<ZeroLiquidNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    interactive: Boolean,
    onContact: (Float) -> Unit,
) {
    val colors = ZeroTheme.colors
    val glassEnabled = LocalZeroGlassSettings.current.enabled
    val view = LocalView.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val select by rememberUpdatedState(onSelect)
    val contact by rememberUpdatedState(onContact)
    val selected = selectedIndex.coerceIn(items.indices)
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
                    contact((1f - (width - x) / (cell * .58f)).coerceIn(0f, 1f))
                }
            } finally {
                pressedIndex = -1
                fingerPosition = Float.NaN
                contact(0f)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cell = maxWidth / items.size
        ZeroGlassHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                Box(
                    Modifier.align(Alignment.Center).fillMaxWidth().height(CapsuleHeight)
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
                            else colors.textSecondary
                            Column(
                                Modifier.weight(1f).fillMaxHeight().then(if (!interactive) Modifier else
                                    Modifier.selectable(index == selected, role = Role.Tab) {
                                        view.zeroHaptic(ZeroHaptic.SelectionTick)
                                        select(index)
                                    }.semantics { contentDescription = item.label }),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(item.icon, null, modifier = Modifier.size(23.dp), tint = tint)
                                Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint)
                            }
                        }
                    }
                }
            },
            overlayContent = {
                DockLens(cell, position, lift)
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
    if (LocalView.current.isHardwareAccelerated) {
        ZeroGlassSurface(
            modifier,
            amountOverride = 1f,
            lensScale = expansion,
            lensUnderlay = ZeroTheme.colors.surfaceElevated,
        ) {}
    } else {
        Box(modifier.background(ZeroAccentBlue.copy(alpha = .16f), CircleShape))
    }
}
