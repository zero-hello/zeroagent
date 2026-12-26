package me.rerere.zeroagent.ui.components.message

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiMessageBubble
import ui.feice.mochi.basic.MochiMessageBubbleDefaults
import ui.feice.mochi.basic.MochiMessagePosition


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
    val position = when {
        joinsPrevious && joinsNext -> MochiMessagePosition.Middle
        joinsPrevious -> MochiMessagePosition.Last
        joinsNext -> MochiMessagePosition.First
        else -> MochiMessagePosition.Single
    }
    val base = MochiMessageBubbleDefaults.colors(user)
    val colors = if (user) base else base.copy(container = base.container.copy(alpha = opacity.coerceIn(0f, 1f)))
    // Keep one rich-content slot from the accepted event through the final token.
    MochiMessageBubble(outgoing = user, position = position, colors = colors,
        modifier = if (onClick == null) modifier else modifier.clickable(onClick = onClick),
        contentPadding = PaddingValues(0.dp)) {
        CompositionLocalProvider(LocalContentColor provides colors.content, content = content)
    }
}
