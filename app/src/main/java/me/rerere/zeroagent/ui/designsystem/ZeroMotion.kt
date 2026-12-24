package me.rerere.zeroagent.ui.designsystem

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring

object ZeroMotion {
    fun <T> snappy(): FiniteAnimationSpec<T> = io.github.neoruaa.glasmio.core.GlasmioMotion.spring()
    fun <T> bouncy(): FiniteAnimationSpec<T> = io.github.neoruaa.glasmio.core.GlasmioMotion.spring()
    fun <T> fluid(): FiniteAnimationSpec<T> = io.github.neoruaa.glasmio.core.GlasmioMotion.spring()
}
