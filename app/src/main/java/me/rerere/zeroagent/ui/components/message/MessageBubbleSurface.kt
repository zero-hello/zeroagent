package me.rerere.zeroagent.ui.components.message

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.LayoutDirection
import me.rerere.zeroagent.ui.designsystem.ZeroMessageBlue
import me.rerere.zeroagent.ui.designsystem.ZeroOnAccentBlue

/** Shared by real conversation messages and the live appearance preview. */
@Composable
fun MessageBubbleSurface(
    user: Boolean,
    opacity: Float,
    generating: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    joinsPrevious: Boolean = false,
    joinsNext: Boolean = false,
    showTail: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = ZeroTheme.colors
    val base = if (user) ZeroMessageBlue else colors.surfaceElevated.copy(alpha = opacity.coerceIn(0f, 1f))
    val foreground = if (user) ZeroOnAccentBlue else colors.textPrimary
    val shape = RoundedCornerShape(
        topStart = if (!user && joinsPrevious) 5.dp else 20.dp,
        topEnd = if (user && joinsPrevious) 5.dp else 20.dp,
        bottomStart = if (!user && (showTail || joinsNext)) 5.dp else 20.dp,
        bottomEnd = if (user && (showTail || joinsNext)) 5.dp else 20.dp,
    )
    val withTail = if (showTail) modifier.drawWithCache {
        val onRight = user == (layoutDirection == LayoutDirection.Ltr)
        val edge = if (onRight) size.width else 0f
        val side = if (onRight) 1f else -1f
        val width = 8.dp.toPx()
        val height = 12.dp.toPx()
        val bottom = size.height
        val tail = Path().apply {
            moveTo(edge - side * width, bottom - height)
            cubicTo(edge - side * width * 0.15f, bottom - height, edge - side * width * 0.5f,
                bottom - height * 0.12f, edge + side * width * 0.7f, bottom)
            quadraticTo(edge - side * width * 0.3f, bottom, edge - side * width, bottom - height * 0.12f)
            close()
        }
        onDrawBehind { drawPath(tail, base) }
    } else modifier
    val borderColor = androidx.compose.animation.animateColorAsState(
        targetValue = when {
            user -> Color.Transparent
            generating -> colors.accentOlive
            else -> colors.borderSubtle
        }, label = "Message border",
    ).value
    val border = BorderStroke(1.dp, borderColor)
    if (onClick != null) Surface(onClick = onClick, modifier = withTail, shape = shape,
        color = base, contentColor = foreground, border = border, content = content)
    else Surface(modifier = withTail, shape = shape, color = base, contentColor = foreground,
        border = border, content = content)
}
