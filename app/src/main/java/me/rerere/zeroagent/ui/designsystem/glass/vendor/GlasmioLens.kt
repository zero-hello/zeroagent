/*
 * Copyright 2026 Glasmio contributors
 * SPDX-License-Identifier: Apache-2.0
 * Adapted from NEORUAA/Glasmio at 4e40d2b5a7a8208653ff3920432d6e471f72fdc7.
 * Modified for ZeroAgent's continuous field, optical transfer and touch uniforms.
 */
package me.rerere.zeroagent.ui.designsystem.glass.vendor

import android.graphics.RenderEffect
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import io.github.neoruaa.glasmio.glass.render.BackdropEffectScope
import io.github.neoruaa.glasmio.glass.render.asAndroidRuntimeShader
import io.github.neoruaa.glasmio.glass.render.effects.effect
import me.rerere.zeroagent.ui.designsystem.glass.GlassTouchSample

/** Replicate the actual page texels before the Gaussian reads transparent capture padding. */
@RequiresApi(33)
internal fun BackdropEffectScope.clampGlassSource(bounds: Rect) {
    if (bounds.width < 1f || bounds.height < 1f || !bounds.width.isFinite() || !bounds.height.isFinite()) return
    if (bounds.left <= -padding && bounds.top <= -padding &&
        bounds.right >= size.width + padding && bounds.bottom >= size.height + padding) return
    val shader = obtainRuntimeShader("ZeroGlass.ClampPage", ClampPageShader)
    shader.setFloatUniform("pageBounds", bounds.left + padding + .5f, bounds.top + padding + .5f,
        bounds.right + padding - .5f, bounds.bottom + padding - .5f)
    effect(RenderEffect.createRuntimeShaderEffect(shader.asAndroidRuntimeShader(), "content").asComposeRenderEffect())
}

private const val ClampPageShader = """
uniform shader content;
uniform float4 pageBounds;
half4 main(float2 p) { return content.eval(clamp(p, pageBounds.xy, pageBounds.zw)); }
"""

@RequiresApi(33)
internal fun BackdropEffectScope.glasmioLens(
    refractionHeight: Float,
    refractionAmount: Float,
    dispersion: Float,
    specular: Float,
    readingPolarity: Float,
    press: Float,
    morph: Float,
    anchor: TransformOrigin,
    touch: GlassTouchSample,
) {
    if (size.minDimension <= 0f) return
    // Creation, uniform binding and child-shader binding deliberately propagate failures.
    val shader = obtainRuntimeShader("Glasmio.SDF.Refraction", GlassRefractionShader)
    val point = touch.point.takeIf { it.isSpecified } ?: Offset(size.width * .5f, size.height * .5f)
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("cornerRadii", glassCornerRadii(shape, size, layoutDirection, this))
    shader.setFloatUniform("capturePadding", padding)
    shader.setFloatUniform("height", refractionHeight)
    shader.setFloatUniform("amount", refractionAmount)
    shader.setFloatUniform("spread", dispersion)
    shader.setFloatUniform("specular", specular)
    shader.setFloatUniform("readingPolarity", readingPolarity)
    shader.setFloatUniform("press", press.coerceIn(0f, 1f))
    shader.setFloatUniform("touchPoint", point.x, point.y)
    shader.setFloatUniform("velocity", touch.velocity.x, touch.velocity.y)
    shader.setFloatUniform("wave", touch.wave)
    shader.setFloatUniform("morph", morph.coerceIn(0f, 1f))
    shader.setFloatUniform("anchor", anchor.pivotFractionX, anchor.pivotFractionY)
    effect(RenderEffect.createRuntimeShaderEffect(shader.asAndroidRuntimeShader(), "content").asComposeRenderEffect())
}

internal const val GlassRefractionShader = GlassSdfShader + NativeGlassRefractionFunctions + """
uniform shader content;
uniform float capturePadding;
uniform float height;
uniform float amount;
uniform float spread;
uniform float specular;
uniform float readingPolarity;
uniform float press;
uniform float2 touchPoint;
uniform float2 velocity;
uniform float wave;
uniform float morph;
uniform float2 anchor;

half4 glassSample(float2 coordinate) {
    // Sample texel centres. The padded area is for the blur pass, not an unbounded portal.
    float2 lower = float2(capturePadding + 0.5);
    float2 upper = max(lower, size + capturePadding - 0.5);
    return content.eval(clamp(coordinate, lower, upper));
}
""" + NativeGlassSpectralFunctions + SupplementalGlassFunctions + """
half4 main(float2 coordinate) {
    float2 p = coordinate - capturePadding;
    float3 field = glassField(p);
    float sd = field.x;
    if (sd >= 0.5) return half4(0.0);
    float coverage = 1.0 - smoothstep(-0.5, 0.5, sd);
    float neck = 4.0 * morph * (1.0 - morph);
    float shortSide = min(size.x, size.y);
    if (neck > 0.0) {
        float radius = shortSide * 0.24;
        float2 seed = clamp(size * anchor, float2(radius), size - radius);
        float2 v = p - seed;
        float3 lobe = float3(length(v) - radius, glassUnit(v));
        field = glassSmoothMin(field, lobe, radius * neck);
    }
    if (field.x <= -height && press <= 0.0 && wave >= 1.0) {
        return glassReadingContrast(content.eval(coordinate), sd, readingPolarity) * half(coverage);
    }
    float2 profile = glassHeightSlope(field.x, height);
    float2 slope = field.yz * profile.y;
    if (press > 0.0 || wave < 1.0) {
        slope += glassTouchSlope(p - touchPoint, shortSide * 0.51, press, wave, velocity);
    }
    float3 n = normalize(float3(slope, 1.0));
    float depth = amount * (0.85 + 0.25 * profile.x);
    float IOR_G = 1.515;
    half4 green = glassSample(coordinate + glassSnell(n, IOR_G, depth));
    float2 halfSize = size * 0.5;
    float delta = spread * glassPrismalSpread(p - halfSize, halfSize, green);
    float IOR_R = IOR_G - delta;
    float IOR_B = IOR_G + delta;
    half4 red = glassSample(coordinate + glassSnell(n, IOR_R, depth));
    half4 blue = glassSample(coordinate + glassSnell(n, IOR_B, depth));
    half4 result = glassReadingContrast(glassSpectrum(red, green, blue), sd, readingPolarity);
    float2 sun = float2(-0.59, -0.81);
    float2 aim = (touchPoint - halfSize) / max(halfSize, float2(1.0));
    float2 light = glassUnit(sun + press * (1.25 * aim + 0.86 * velocity));
    float shine = specular * glassCaustic(sd, n, light, press, IOR_G);
    result.rgb += max(half3(result.a) - result.rgb, half3(0.0)) * half(shine);
    return glassDither(result, coordinate, spread) * half(coverage);
}
"""
