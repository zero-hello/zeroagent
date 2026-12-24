package me.rerere.zeroagent.ui.designsystem

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState

import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioCard
import me.rerere.zeroagent.ui.designsystem.glass.controlBackdrop

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic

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
    GlasmioButton(
        modifier = modifier.heightIn(min = 48.dp), backdrop = controlBackdrop(), enabled = enabled,
        onClick = { view.zeroHaptic(ZeroHaptic.SoftImpact); onClick() },
    ) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) colors.textPrimary else colors.textMuted) {
            if (selected) ZeroStatusDot(animated = pulse)
            content()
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
    GlasmioIconButton(
        modifier = modifier.minimumInteractiveComponentSize(), size = 48.dp,
        backdrop = controlBackdrop(), enabled = enabled, onClick = onClick,
    ) {
        CompositionLocalProvider(LocalContentColor provides ink, content = content)
    }
}

@Composable
fun ZeroHairlineCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    GlasmioCard(modifier, backdrop = controlBackdrop()) { Column(content = content) }
}

@Composable
fun ZeroHairlineCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlasmioCard(modifier, backdrop = controlBackdrop(), onClick = onClick) { Column(content = content) }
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
    val feedback = rememberZeroFeedback()
    // This switch can itself be part of the sampled page. Combine only the
    // surrounding surface colour and Glasmio's live rail, never its parent layer.
    val surround = rememberCanvasBackdrop(ZeroTheme.colors.surface)
    // A parent preference can own the tap. Keep just the state on its read-only switch.
    val target = if (onCheckedChange != null) modifier else modifier.clearAndSetSemantics {
        role = Role.Switch
        toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
    }
    Box(target.sizeIn(minWidth = touchTarget, minHeight = touchTarget), contentAlignment = Alignment.Center) {
        GlasmioSwitch(
            checked = checked,
            enabled = enabled && onCheckedChange != null,
            onCheckedChange = { next ->
                if (onCheckedChange != null && next != checked) {
                    feedback(ZeroFeedbackEvent.Toggle)
                    onCheckedChange(next)
                }
            },
            backdrop = surround,
            onTintColor = ZeroAccentBlue,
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
    ZeroGlassSurface(modifier.fillMaxWidth(), shape = ContinuousRoundedRectangle(16.dp), role = GlassRole.Composer) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp).width(2.dp).fillMaxHeight().background(colors.accentOlive))
            Text(quote, Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
                color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Box(Modifier.padding(end = 4.dp).size(44.dp).clickable(
                interactionSource = null, indication = null, role = Role.Button, onClick = onClose,
            ), contentAlignment = Alignment.Center) {
                Icon(ZeroIcons.Close, closeDescription, Modifier.size(18.dp))
            }
        }
    }
}
