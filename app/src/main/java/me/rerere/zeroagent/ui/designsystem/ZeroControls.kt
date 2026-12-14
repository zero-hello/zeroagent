package me.rerere.zeroagent.ui.designsystem

import android.os.Build
import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import me.rerere.zeroagent.ui.designsystem.glass.ZeroControlLayer
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassSettings
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.lerp
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalView
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun ZeroCapsuleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    pulse: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = ZeroTheme.colors
    val view = LocalView.current
    ZeroGlassSurface(
        modifier = modifier.heightIn(min = 48.dp).clickable(
            interactionSource = null, indication = null, enabled = enabled, role = Role.Button,
            onClick = { view.zeroHaptic(ZeroHaptic.SoftImpact); onClick() },
        ),
        role = GlassRole.Button,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides if (enabled) colors.textPrimary else colors.textMuted) {
                if (selected) ZeroStatusDot(animated = pulse)
                content()
            }
        }
    }
}

@Composable
fun ZeroIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    ZeroGlassIconAction(
        onClick = { view.zeroHaptic(ZeroHaptic.SoftImpact); onClick() },
        modifier = modifier, enabled = enabled, content = content,
    )
}

/** Use a single hit target and a single optical surface, including in a Material toolbar. */
@Composable
internal fun ZeroGlassIconAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: GlassRole = GlassRole.Button,
    content: @Composable () -> Unit,
) {
    val ink = if (enabled) ZeroTheme.colors.textPrimary else ZeroTheme.colors.textMuted
    ZeroGlassSurface(
        modifier = modifier.minimumInteractiveComponentSize().size(48.dp).clickable(
            interactionSource = null, indication = null, enabled = enabled, role = Role.Button, onClick = onClick,
        ),
        shape = CircleShape,
        role = role,
    ) {
        CompositionLocalProvider(LocalContentColor provides ink, content = content)
    }
}

@Composable
fun ZeroHairlineCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = ZeroTheme.colors
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = colors.surface,
        contentColor = colors.textPrimary, border = BorderStroke(1.dp, colors.borderSubtle)) {
        Column(content = content)
    }
}

@Composable
fun ZeroHairlineCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ZeroTheme.colors
    val shape = MaterialTheme.shapes.large
    val interactions = remember { MutableInteractionSource() }
    val view = LocalView.current
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .96f else 1f, ZeroMotion.snappy(), label = "Card press")
    Column(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.borderSubtle, shape)
            .clickable(interactions, indication = null, role = Role.Button, onClick = { view.zeroHaptic(ZeroHaptic.SoftImpact); onClick() }),
        content = content,
    )
}

@Composable
fun ZeroAnimatedSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    touchTarget: Dp = 48.dp,
    interactionSource: MutableInteractionSource? = null,
) {
    val colors = ZeroTheme.colors
    val feedback = rememberZeroFeedback()
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    var dragging by remember { mutableStateOf(false) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (rtl) -1f else 1f
    val glass = LocalZeroGlassSettings.current.enabled
    val nativeThumb = glass && Build.VERSION.SDK_INT >= 33 && LocalView.current.isHardwareAccelerated
    val update by rememberUpdatedState(onCheckedChange)
    val currentChecked by rememberUpdatedState(checked)
    val target = if (checked) 1f else 0f
    val position = remember { mutableFloatStateOf(target) }
    LaunchedEffect(dragging, target) {
        if (!dragging) animate(position.floatValue, target, animationSpec = spring(.72f, 600f)) { value, _ ->
            if (!dragging) position.floatValue = value
        }
    }
    val x = position.floatValue.coerceIn(0f, 1f)
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateFloatAsState(
        if (!glass) 0f else if (pressed || dragging) 1f else 4f * x * (1f - x),
        spring(.72f, 600f), label = "Switch thumb lift",
    )
    val dragThumb = Modifier.pointerInput(enabled, rtl) {
        if (!enabled) return@pointerInput
        val travel = 20.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val initial = position.floatValue.coerceIn(0f, 1f)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                    val delta = change.position - down.position
                    if (!change.pressed) {
                        if (dragging) {
                            change.consume()
                            val next = initial + direction * delta.x / travel >= .5f
                            if (next != currentChecked) {
                                feedback(ZeroFeedbackEvent.Toggle)
                                update?.invoke(next)
                            }
                        }
                        break
                    }
                    if (!dragging) {
                        if (abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) > abs(delta.x)) break
                        if (abs(delta.x) < viewConfiguration.touchSlop) continue
                        dragging = true
                    }
                    change.consume()
                    position.floatValue = (initial + direction * delta.x / travel).coerceIn(0f, 1f)
                }
            } finally {
                dragging = false
            }
        }
    }
    Box(
        modifier.sizeIn(minWidth = touchTarget, minHeight = touchTarget)
            .then(if (onCheckedChange != null) dragThumb.toggleable(checked, interaction, null, enabled, Role.Switch) {
                feedback(ZeroFeedbackEvent.Toggle)
                onCheckedChange(it)
            } else Modifier.semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                if (!enabled) disabled()
            }),
        contentAlignment = Alignment.Center,
    ) {
        ZeroControlLayer(
            includePage = true,
            modifier = Modifier.size(44.dp, 24.dp).graphicsLayer { alpha = if (enabled) 1f else .5f },
            sampledContent = {
                Box(Modifier.matchParentSize().background(lerp(colors.borderStrong, colors.accentOlive, x), CircleShape))
            },
            overlayContent = {
                val diameter = 18.dp + 5.dp * lift.coerceIn(0f, 1f)
                val center = 12.dp + 20.dp * x
                ZeroGlassSurface(
                    modifier = Modifier.align(Alignment.CenterStart).offset {
                        IntOffset((center.toPx() - diameter.roundToPx() / 2f).roundToInt(), 0)
                    }.size(diameter).graphicsLayer {
                        val left = center.toPx() - size.width / 2f
                        translationX = direction * (left - left.roundToInt())
                    }, lensScale = lift.coerceIn(0f, 1f), role = GlassRole.SwitchThumb,
                ) {
                    if (!nativeThumb) {
                        Box(Modifier.matchParentSize().background(
                            lerp(colors.textPrimary, colors.background, x).copy(alpha = 1f - .62f * lift.coerceIn(0f, 1f)), CircleShape))
                    }
                }
            },
        )
    }
}

@Composable
fun ZeroStatusDot(modifier: Modifier = Modifier, animated: Boolean = false) {
    val colors = ZeroTheme.colors
    val pulse = if (animated) rememberInfiniteTransition(label = "Status").animateFloat(
        initialValue = .50f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "Pulse",
    ) else null
    Box(modifier.size(7.dp).graphicsLayer { alpha = pulse?.value ?: 1f }.background(colors.accentOlive, CircleShape))
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun ZeroFoldedLogo(modifier: Modifier = Modifier, animate: Boolean = true) {
    ZeroAgentMark(modifier)
}

@Composable
fun ZeroQuotePreviewCard(quote: String, closeDescription: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ZeroTheme.colors
    ZeroGlassSurface(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), role = GlassRole.Composer) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp).width(2.dp).fillMaxHeight().background(colors.accentOlive))
            Text(quote, Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
                color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            ZeroIconButton(onClose, modifier = Modifier.padding(end = 4.dp)) {
                Icon(ZeroIcons.Close, closeDescription, Modifier.size(18.dp))
            }
        }
    }
}
