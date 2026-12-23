package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.InteractiveHighlight
import kotlin.math.tanh

// Bound the vector length, including diagonal pulls and spring overshoot.
internal fun tetherOffset(drag: Offset, radius: Float): Offset {
    val distance = drag.getDistance()
    if (distance < .001f || radius <= 0f) return Offset.Zero
    return drag * (radius * tanh(distance / (radius * 5f)) / distance)
}

internal fun controlScale(progress: Float, card: Boolean, spanDp: Float): Float {
    val lift = if (card) -.02f else minOf(.06f, 4f / spanDp.coerceAtLeast(1f))
    return 1f + lift * progress.coerceIn(-.12f, if (card) 1f else 1.12f)
}

/** The outer hit box stays still. Only its painted face follows the finger. */
@Composable
internal fun Modifier.tetheredFace(role: GlassRole, enabled: Boolean, inline: InteractiveHighlight?): Modifier {
    if (!enabled) return this
    val scope = rememberCoroutineScope()
    val touch = inline ?: remember(scope) { InteractiveHighlight(scope) }
    val observer = if (inline == null) touch.gestureModifier else Modifier
    return then(observer).graphicsLayer {
        clip = false
        val card = role == GlassRole.Card
        val delta = if (card) Offset.Zero else tetherOffset(touch.offset, 4.dp.toPx())
        translationX = delta.x
        translationY = delta.y
        scaleX = controlScale(touch.pressProgress, card, size.maxDimension / density)
        scaleY = scaleX
    }
}
