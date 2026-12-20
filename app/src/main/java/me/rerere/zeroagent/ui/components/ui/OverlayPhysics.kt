package me.rerere.zeroagent.ui.components.ui

internal object OverlayPhysics {
    const val damping = .64f
    const val stiffness = 390f

    // The native menu has separate envelope and content channels. Keep the pivot stable
    // while the long axis trails the width and the glass rebounds past the resting edge.
    fun extent(source: Int, target: Int, progress: Float, horizontal: Boolean): Int {
        val p = progress.coerceIn(-.07f, 1.09f)
        val stretch = p * (1f - p) * (if (horizontal) .24f else -.16f)
        return (source + (target - source) * (p + stretch)).toInt().coerceAtLeast(1)
    }
    fun reveal(progress: Float): Float {
        val t = ((progress - .48f) / .47f).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
    fun progress(open: Float, back: Float) = open * (1f - .32f * back.coerceIn(0f, 1f))
    fun dialogScale(progress: Float) = .86f + .14f * progress
    fun alpha(open: Float) = (open * 3.4f).coerceIn(0f, 1f)
    fun drag(raw: Float, height: Float): Float = if (raw >= 0) raw else {
        val limit = height.coerceAtLeast(1f) * .07f
        raw / (1f - raw / limit)
    }
    // Drag the entire composited pane, then settle from that position to the off-screen edge.
    fun sheetOffset(open: Float, raw: Float, height: Float, margin: Float) =
        drag(raw, height) * open + (height + margin) * (1f - open)
    fun dismiss(drag: Float, height: Float, velocity: Float, density: Float) =
        height > 0 && (drag > height * .32f || (drag > 24 * density && velocity > 1150 * density))
}

/** A close can only win once, even when back and an outside tap arrive on the same frame. */
internal class OverlayGate {
    var closing = false
        private set
    fun begin(): Boolean {
        if (closing) return false
        closing = true
        return true
    }
    fun reset() { closing = false }
}
