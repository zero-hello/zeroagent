package io.github.neoruaa.glasmio.glass

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Reserve the non-interactive top gutter. Only claim a single pointer once it crosses slop.
 * Moving the window (for wrap-content popups) keeps its touchable region over the panel. */
@Stable
class PanelDrag {
    var offset by mutableStateOf(IntOffset.Zero)
        private set
    private var settle: Job? = null

    @Composable
    fun handle(modifier: Modifier = Modifier, title: Boolean = false): Modifier {
        val scope = rememberCoroutineScope()
        return modifier.pointerInput(this, title) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                if (down.isConsumed || down.position.y > (if (title) 44.dp else 10.dp).toPx()) return@awaitEachGesture
                var delta = Offset.Zero
                var held = false
                var origin = IntOffset.Zero
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.singleOrNull() ?: break
                        if (change.id != down.id || change.isConsumed) break
                        if (!change.pressed) {
                            if (held) change.consume()
                            break
                        }
                        delta += change.positionChange()
                        if (!held && delta.getDistance() <= viewConfiguration.touchSlop) continue
                        if (!held) {
                            settle?.cancel()
                            held = true
                            origin = offset
                        }
                        change.consume()
                        val reach = 96.dp.roundToPx()
                        val next = origin + delta.round()
                        offset = IntOffset(next.x.coerceIn(-reach, reach), next.y.coerceIn(-reach, reach))
                    }
                } finally {
                    if (held) {
                        val from = offset
                        settle = scope.launch {
                            animate(1f, 0f, animationSpec = spring(.76f, 440f)) { value, _ ->
                                offset = Offset(from.x * value, from.y * value).round()
                            }
                            offset = IntOffset.Zero
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Modifier.panelDrag(title: Boolean = false): Modifier {
    val drag = remember { PanelDrag() }
    return drag.handle(absoluteOffset { drag.offset }, title)
}
