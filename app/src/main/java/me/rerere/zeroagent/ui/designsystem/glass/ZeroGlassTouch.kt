package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import kotlin.math.exp

/** Local pixels in the consumer's unscaled frame. Velocity is normalized to 1800 dp/s. */
internal data class GlassTouchSample(
    val point: Offset,
    val velocity: Offset,
    val pressure: Float,
    val wave: Float,
) {
    companion object {
        val Idle = GlassTouchSample(Offset.Unspecified, Offset.Zero, 0f, 1f)
    }
}

internal val LocalGlassControlTouch = staticCompositionLocalOf<GlassTouch?> { null }

/** Receives the initial pass, including down on an empty track, without claiming the gesture. */
internal class GlassTouch {
    var held by mutableStateOf(false)
    var stroke by mutableIntStateOf(0)
    lateinit var pressure: State<Float>
    val wave = Animatable(1f)
    private var point by mutableStateOf(Offset.Unspecified)
    private var velocity by mutableStateOf(Offset.Zero)
    private var source: LayoutCoordinates? = null

    val observer = Modifier.onPlaced { source = it }.pointerInput(this) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            point = down.position
            velocity = Offset.Zero
            held = true
            stroke++
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val dt = (change.uptimeMillis - change.previousUptimeMillis).coerceIn(1L, 100L).toFloat()
                    val delta = (change.position - change.previousPosition) * (1000f / (dt * density * 1800f))
                    val speed = delta / delta.getDistance().coerceAtLeast(1f)
                    velocity += (speed - velocity) * (1f - exp(-dt / 26f))
                    point = change.position
                }
            } finally {
                held = false
            }
        }
    }

    fun sample(size: Size, consumer: LayoutCoordinates?): GlassTouchSample {
        val lift = pressure.value.coerceIn(0f, 1f)
        val phase = wave.value
        if (lift == 0f && phase == 1f) return GlassTouchSample.Idle
        val frame = source ?: return GlassTouchSample.Idle
        if (!frame.isAttached || consumer?.isAttached != true) return GlassTouchSample.Idle
        // localPositionOf includes all fractional translations, ancestor scale and rotation.
        val local = consumer.localPositionOf(frame, point)
        if (!local.x.isFinite() || !local.y.isFinite()) return GlassTouchSample.Idle
        val localVelocity = consumer.localPositionOf(frame, point + velocity * 16f) - local
        return GlassTouchSample(
            point = Offset(local.x.coerceIn(0f, size.width), local.y.coerceIn(0f, size.height)),
            velocity = localVelocity / localVelocity.getDistance().coerceAtLeast(16f),
            pressure = lift,
            wave = phase,
        )
    }
}

@Composable
internal fun rememberGlassTouch(): GlassTouch {
    val touch = remember { GlassTouch() }
    touch.pressure = animateFloatAsState(
        if (touch.held) 1f else 0f,
        if (touch.held) spring(.72f, 600f) else spring(.62f, 360f),
        label = "Glass touch depth",
    )
    LaunchedEffect(touch.stroke) {
        if (touch.stroke == 0) return@LaunchedEffect
        touch.wave.snapTo(0f)
        touch.wave.animateTo(1f, tween(460, easing = LinearEasing))
    }
    return touch
}
