package io.github.neoruaa.glasmio.glass

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.delay

// On very fast displays, wait until the next useful pulse before subscribing to the
// platform clock. Repeatedly requesting and discarding frames also wakes the UI thread.
fun glassFrameWaitMillis(hz: Float, elapsedNs: Long): Long {
    if (!hz.isFinite() || hz <= 120.5f) return 0L
    val pulse = (1_000_000_000.0 / hz).toLong()
    val budget = if (hz > 240.5f) 16_666_667L else 8_333_333L
    return (budget - pulse - elapsedNs.coerceAtLeast(0L)).coerceAtLeast(0L) / 1_000_000L
}

class GlassMotionClock(private val display: MonotonicFrameClock, private val hz: Float) : MonotonicFrameClock {
    private var last = 0L
    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
        if (last != 0L) delay(glassFrameWaitMillis(hz, System.nanoTime() - last))
        return display.withFrameNanos { time ->
            last = time
            onFrame(time)
        }
    }
}
