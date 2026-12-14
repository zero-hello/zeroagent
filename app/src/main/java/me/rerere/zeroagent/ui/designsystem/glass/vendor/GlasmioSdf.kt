/*
 * Copyright 2026 Glasmio contributors
 * SPDX-License-Identifier: Apache-2.0
 * Adapted from NEORUAA/Glasmio at 4e40d2b5a7a8208653ff3920432d6e471f72fdc7.
 */
package me.rerere.zeroagent.ui.designsystem.glass.vendor

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.kyant.shapes.RoundedRectangularShape

/** Geometry stays in logical surface pixels; shape clipping retains the original continuous path. */
internal fun glassCornerRadii(shape: Shape, size: Size, direction: LayoutDirection, density: Density): FloatArray {
    val limit = size.minDimension / 2f
    fun bounded(a: Float, b: Float, c: Float, d: Float) =
        floatArrayOf(a.coerceIn(0f, limit), b.coerceIn(0f, limit), c.coerceIn(0f, limit), d.coerceIn(0f, limit))
    if (shape is RoundedRectangularShape) {
        val corners = shape.corners(size, direction, density)
        return bounded(corners.topLeft, corners.topRight, corners.bottomRight, corners.bottomLeft)
    }
    if (shape is CornerBasedShape) {
        val ltr = direction == LayoutDirection.Ltr
        return bounded(
            (if (ltr) shape.topStart else shape.topEnd).toPx(size, density),
            (if (ltr) shape.topEnd else shape.topStart).toPx(size, density),
            (if (ltr) shape.bottomEnd else shape.bottomStart).toPx(size, density),
            (if (ltr) shape.bottomStart else shape.bottomEnd).toPx(size, density),
        )
    }
    return when (val outline = shape.createOutline(size, direction, density)) {
        is Outline.Rectangle -> FloatArray(4)
        is Outline.Rounded -> bounded(outline.roundRect.topLeftCornerRadius.x,
            outline.roundRect.topRightCornerRadius.x, outline.roundRect.bottomRightCornerRadius.x,
            outline.roundRect.bottomLeftCornerRadius.x)
        is Outline.Generic -> FloatArray(4) { limit }
    }
}

/**
 * The primitive below returns (distance in raster px, outward unit gradient). On a straight
 * edge the normal is constant. At a rounded shoulder replace t² by t²[1-(1-t/k)³], so its
 * first and second derivatives vanish at zero and join those of t² at k. This produces a G2
 * transition into the circular endcap, including when two shoulders meet in a squircle.
 */
internal const val GlassSdfShader = """
uniform float2 size;
uniform float4 cornerRadii;

float2 glassUnit(float2 v) {
    return v / max(length(v), 0.00001);
}
float3 glassField(float2 p) {
    float2 halfSize = 0.5 * size;
    float2 x = p - halfSize;
    float r = x.y < 0.0 ? (x.x < 0.0 ? cornerRadii.x : cornerRadii.y)
                        : (x.x < 0.0 ? cornerRadii.w : cornerRadii.z);
    float2 q = abs(x) - halfSize + r;
    float2 quadrant = float2(x.x < 0.0 ? -1.0 : 1.0, x.y < 0.0 ? -1.0 : 1.0);
    if (min(q.x, q.y) <= 0.0) {
        float2 axis = q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
        return float3(max(q.x, q.y) - r, quadrant * axis);
    }
    float shoulder = max(0.001, r * 0.44);
    float2 v = max(1.0 - q / shoulder, 0.0);
    float2 weight = 1.0 - v * v * v;
    float radial = sqrt(max(dot(q * q, weight), 0.0));
    float2 gradient = q * (2.0 * weight + 3.0 * q * v * v / shoulder);
    // Convert the implicit residual to physical normal distance at the contour.
    float scale = 2.0 * radial / max(length(gradient), 0.00001);
    return float3((radial - r) * clamp(scale, 0.85, 1.15), quadrant * glassUnit(gradient));
}
"""
