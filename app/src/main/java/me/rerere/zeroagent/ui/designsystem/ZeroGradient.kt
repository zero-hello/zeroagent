package me.rerere.zeroagent.ui.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces

/** Android shaders require the same color space for every stop, including fully transparent stops. */
internal fun List<Color>.normalizeColorSpace(targetSpace: ColorSpace = ColorSpaces.Srgb): List<Color> =
    if (all { it.colorSpace == targetSpace }) this else map { it.convert(targetSpace) }
