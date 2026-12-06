package me.rerere.zeroagent.ui.components.message

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Shared by real conversation messages and the live appearance preview. */
@Composable
fun MessageBubbleSurface(
    user: Boolean,
    opacity: Float,
    generating: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = ZeroTheme.colors
    val dark = colors.background.luminance() < 0.5f
    val base = if (user) Color(0xFF0A84FF) else if (dark) Color(0xFF222222) else colors.surface
    val foreground = if (user) Color.White else if (dark) Color(0xFFF5F5F5) else colors.textPrimary
    val shape = RoundedCornerShape(
        topStart = 20.dp, topEnd = 20.dp,
        bottomStart = if (user) 20.dp else 6.dp,
        bottomEnd = if (user) 6.dp else 20.dp,
    )
    val borderColor = androidx.compose.animation.animateColorAsState(
        targetValue = when {
            user -> Color.Transparent
            generating -> colors.accentOlive
            else -> colors.borderSubtle
        }, label = "Message border",
    ).value
    val border = BorderStroke(1.dp, borderColor)
    if (onClick != null) Surface(onClick = onClick, modifier = modifier, shape = shape,
        color = base, contentColor = foreground, border = border, content = content)
    else Surface(modifier = modifier, shape = shape, color = base, contentColor = foreground,
        border = border, content = content)
}
