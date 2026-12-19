package me.rerere.zeroagent.ui.components.ui

internal object OverlayPhysics {
    const val damping = .72f
    const val stiffness = 430f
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
