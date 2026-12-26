package me.rerere.zeroagent.ui.mochi

import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.basic.MochiIconButton
import app.zeroagent.mochi.mochiRoundedShape

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState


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
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic

@Composable
fun ZeroStatusDot(modifier: Modifier = Modifier, animated: Boolean = false) {
    val colors = AppPalette.colors
    val pulse = if (animated) rememberInfiniteTransition(label = "Status").animateFloat(
        initialValue = .50f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "Pulse",
    ) else null
    Box(modifier.size(7.dp).graphicsLayer { alpha = pulse?.value ?: 1f }.background(colors.accentOlive, MochiCapsule))
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun ZeroFoldedLogo(modifier: Modifier = Modifier, animate: Boolean = true) {
    ZeroAgentMark(modifier)
}

@Composable
fun ZeroQuotePreviewCard(quote: String, closeDescription: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppPalette.colors
    RoutePanel(modifier.fillMaxWidth(), shape = mochiRoundedShape(16.dp), role = PanelKind.Composer) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp).width(2.dp).fillMaxHeight().background(colors.accentOlive))
            Text(quote, Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
                color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            MochiIconButton(onClick = onClose, modifier = Modifier.padding(end = 4.dp)) {
                Icon(ZeroIcons.Close, closeDescription, Modifier.size(18.dp))
            }
        }
    }
}
