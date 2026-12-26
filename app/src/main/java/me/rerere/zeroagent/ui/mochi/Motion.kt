package me.rerere.zeroagent.ui.mochi

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import ui.feice.mochi.theme.defaultMotionScheme

/** Adapt Mochi's Float specs to AndroidX Dp / IntOffset transitions. */
object AppMotion {
    private fun <T> spec(source: FiniteAnimationSpec<Float>): FiniteAnimationSpec<T> {
        val spring = source as SpringSpec<Float>
        return SpringSpec(dampingRatio = spring.dampingRatio, stiffness = spring.stiffness)
    }
    fun <T> snappy() = spec<T>(defaultMotionScheme().fastSpatial)
    fun <T> fluid() = spec<T>(defaultMotionScheme().defaultSpatial)
}
