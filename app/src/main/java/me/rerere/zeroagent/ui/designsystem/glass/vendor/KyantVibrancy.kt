/*
 * Copyright 2025 Kyant
 * SPDX-License-Identifier: Apache-2.0
 * Adapted from AndroidLiquidGlass, backdrop/effects/ColorFilter.kt,
 * at 28df770f7a7b4e5aec58b3a27e4e242c72739625.
 */
package me.rerere.zeroagent.ui.designsystem.glass.vendor

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import io.github.neoruaa.glasmio.glass.render.BackdropEffectScope
import io.github.neoruaa.glasmio.glass.render.effects.colorFilter

/** Kyant's color-controls matrix specialized to saturation with unit contrast. */
internal fun BackdropEffectScope.kyantVibrancy(saturation: Float) {
    if (saturation == 1f) return
    val inverse = 1f - saturation
    val r = .213f * inverse
    val g = .715f * inverse
    val b = .072f * inverse
    colorFilter(ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        r + saturation, g, b, 0f, 0f,
        r, g + saturation, b, 0f, 0f,
        r, g, b + saturation, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ))))
}
