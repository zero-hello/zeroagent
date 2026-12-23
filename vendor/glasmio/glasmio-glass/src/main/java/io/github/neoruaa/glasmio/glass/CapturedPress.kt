package io.github.neoruaa.glasmio.glass

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

// The locked 3.3.2 surface and inline host expose click and position separately.
// Use the upstream gesture observer on the same target, with no second motion clock.
@Composable
fun InteractiveHighlight.rememberClickSource(): MutableInteractionSource =
    androidx.compose.runtime.remember(this) { MutableInteractionSource() }

val InteractiveHighlight.positionModifier: Modifier get() = gestureModifier

@Composable
fun Modifier.captureGlassPress(source: MutableInteractionSource?, click: () -> Unit): Modifier {
    val latest = rememberUpdatedState(click)
    if (source == null) return this
    return pointerInput(source) {
        awaitEachGesture {
            val down = awaitFirstDown(pass = PointerEventPass.Initial)
            if (down.type == PointerType.Mouse) return@awaitEachGesture
            down.consume()
            val press = PressInteraction.Press(down.position)
            source.tryEmit(press)
            var released = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val finger = event.changes.firstOrNull { it.id == down.id } ?: break
                    // A parent dictation gesture may claim a long hold on the Initial pass.
                    if (finger.isConsumed) break
                    finger.consume()
                    if (event.changes.any { it.id != down.id && it.pressed }) break
                    if (!finger.pressed) {
                        val p = finger.position
                        val slack = maxOf(viewConfiguration.touchSlop * 2, 24.dp.toPx())
                        released = p.x in -slack..(size.width + slack) && p.y in -slack..(size.height + slack)
                        break
                    }
                }
            } finally {
                source.tryEmit(if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press))
            }
            if (released) latest.value()
        }
    }
}
