package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroAccentBlue
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic
import kotlin.math.floor

@Immutable
data class ZeroLiquidNavItem(val label: String, val icon: ImageVector)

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
    val focus = remember { FocusRequester() }
    val onSelectLatest by rememberUpdatedState(onSelect)
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val contact by animateFloatAsState(maxOf(if (searching) 1f else 0f, dragFraction), spring(.83f, 400f), label = "Search contact")
    LaunchedEffect(searching) { if (searching) focus.requestFocus() }
    val content: @Composable RowScope.() -> Unit = {
        val controls: @Composable BoxScope.() -> Unit = {
            if (searching) {
                val label = stringResource(R.string.agent_hub_search)
                BasicTextField(
                    value = query, onValueChange = onQueryChange, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).focusRequester(focus),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(ZeroAccentBlue),
                    decorationBox = { input ->
                        Box { if (query.isEmpty()) Text(label, color = colors.textSecondary); input() }
                    },
                )
            } else {
                var moving by remember { mutableIntStateOf(-1) }
                val active = moving.takeIf { it >= 0 } ?: selectedIndex
                val position = animateFloatAsState(active.toFloat(), spring(.80f, 440f), label = "Navigation lens")
                val lift = animateFloatAsState(if (moving >= 0) 1f else 0f, spring(.72f, 400f), label = "Navigation lift")
                BoxWithConstraints(
                    Modifier.fillMaxWidth().height(60.dp).selectableGroup().pointerInput(items.size, isRtl) {
                        fun index(x: Float): Int {
                            val physical = floor(x / (size.width.toFloat() / items.size)).toInt().coerceIn(items.indices)
                            return if (isRtl) items.lastIndex - physical else physical
                        }
                        fun updateContact(x: Float) {
                            val endDistance = if (isRtl) x else size.width - x
                            dragFraction = (1f - endDistance / 48.dp.toPx()).coerceIn(0f, 1f)
                        }
                        detectHorizontalDragGestures(
                            onDragStart = { moving = index(it.x); updateContact(it.x) },
                            onDragEnd = { if (moving >= 0) onSelectLatest(moving); moving = -1; dragFraction = 0f },
                            onDragCancel = { moving = -1; dragFraction = 0f },
                        ) { change, _ ->
                            val next = index(change.position.x)
                            if (moving != next) view.zeroHaptic(ZeroHaptic.SelectionTick)
                            moving = next
                            updateContact(change.position.x)
                        }
                    },
                ) {
                    val cell = maxWidth / items.size
                    val lensLayout = Modifier.padding(top = 5.dp).width(cell).height(50.dp).graphicsLayer {
                        val rtl = isRtl
                        translationX = cell.toPx() * position.value * if (rtl) -1 else 1
                        scaleX = .90f + lift.value * .20f
                        scaleY = .94f + lift.value * .40f
                    }
                    if (moving >= 0 && preferences.enabled) {
                        ZeroGlassSurface(lensLayout, amountOverride = .08f) {}
                    } else {
                        Box(lensLayout.background(ZeroAccentBlue.copy(alpha = .18f), CircleShape))
                    }
                    Row(Modifier.fillMaxSize()) {
                        items.forEachIndexed { index, item ->
                            val tint = if (index == active) colors.accentOlive else colors.textSecondary
                            Column(Modifier.weight(1f).fillMaxHeight().selectable(index == selectedIndex, role = Role.Tab) {
                                view.zeroHaptic(ZeroHaptic.SelectionTick)
                                onSelect(index)
                            }.semantics { contentDescription = item.label }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(item.icon, null, modifier = Modifier.size(23.dp), tint = tint)
                                Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint)
                            }
                        }
                    }
                }
            }
        }
        val searchIcon: @Composable BoxScope.() -> Unit = {
            IconButton(onClick = {
                view.zeroHaptic(ZeroHaptic.SoftImpact)
                onSearchToggle()
            }, modifier = Modifier.size(60.dp)) {
                Icon(if (searching) ZeroIcons.Close else ZeroIcons.Search,
                    stringResource(if (searching) android.R.string.cancel else R.string.accessibility_search),
                    tint = colors.textPrimary)
            }
        }
        ZeroGlassSurface(Modifier.weight(1f).height(60.dp), content = controls)
        Spacer(Modifier.width(8.dp))
        ZeroGlassSurface(Modifier.size(60.dp), content = searchIcon)
    }
    val bridgeTint = colors.surfaceElevated
    val bridgeStroke = colors.textPrimary
    val bar = modifier.fillMaxWidth().navigationBarsPadding().imePadding()
        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
    Row(
        if (!preferences.enabled) bar else bar.drawWithCache {
            val ball = 60.dp.toPx()
            val rtl = isRtl
            val ballEdge = if (rtl) ball else size.width - ball
            val spread = if (rtl) -1f else 1f
            val midY = size.height / 2f
            val gap = 8.dp.toPx()
            val neck = Path()
            onDrawBehind {
                val strength = contact.coerceIn(0f, 1f)
                if (strength < .015f) return@onDrawBehind
                val left = ballEdge - (gap + 8.dp.toPx()) * spread
                val right = ballEdge + 8.dp.toPx() * spread
                val center = (left + right) / 2f
                val radius = 18.dp.toPx() * strength
                neck.reset()
                neck.moveTo(left, midY - radius)
                neck.cubicTo(center, midY - radius * .35f, center, midY - radius * .35f, right, midY - radius)
                neck.lineTo(right, midY + radius)
                neck.cubicTo(center, midY + radius * .35f, center, midY + radius * .35f, left, midY + radius)
                neck.close()
                drawPath(neck, bridgeTint.copy(alpha = strength * .84f))
                drawPath(neck, bridgeStroke.copy(alpha = strength * .14f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
        },
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
