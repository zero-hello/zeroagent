/*
 * Copyright 2026 Glasmio contributors
 * SPDX-License-Identifier: Apache-2.0
 * Adapted from NEORUAA/Glasmio at 4e40d2b5a7a8208653ff3920432d6e471f72fdc7.
 */
package me.rerere.zeroagent.ui.designsystem.glass.vendor

import io.github.neoruaa.glasmio.glass.render.BackdropEffectScope
import io.github.neoruaa.glasmio.glass.render.asAndroidRuntimeShader
import android.os.Build
import io.github.neoruaa.glasmio.glass.render.effects.effect
import androidx.compose.ui.graphics.asComposeRenderEffect
import android.graphics.RenderEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.annotation.RequiresApi

/** Recovered native inner/outer rays; chromatic opt-in remains a separate custom control effect. */
@RequiresApi(33)
internal fun BackdropEffectScope.glasmioLens(
    refractionHeight: Float,
    refractionAmount: Float,
    depthEffect: Boolean = false,
    chromaticAberration: Float = 0f,
    outerRefractionHeight: Float = 0f,
    outerRefractionAmount: Float = 0f,
    refractionOpacity: Float = .6f,
    press: Float = 0f,
    morph: Float = 1f,
    anchor: TransformOrigin = TransformOrigin.Center,
) {
    if (Build.VERSION.SDK_INT < 33 || refractionHeight <= 0f || refractionAmount <= 0f || size.minDimension <= 0f) return
    val shader = obtainRuntimeShader("Glasmio.SDF.Refraction", GlassRefractionShader)
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("cornerRadii", glassCornerRadii(shape, size, layoutDirection, this))
    shader.setFloatUniform("capturePadding", padding)
    shader.setFloatUniform("height", refractionHeight)
    shader.setFloatUniform("amount", refractionAmount)
    shader.setFloatUniform("outerHeight", outerRefractionHeight.coerceAtLeast(0f))
    shader.setFloatUniform("outerAmount", outerRefractionAmount.coerceAtLeast(0f))
    shader.setFloatUniform("refractionOpacity", refractionOpacity.coerceIn(0f, 1f))
    shader.setFloatUniform("refractionEdgeWidth", density)
    shader.setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
    shader.setFloatUniform("chromatic", chromaticAberration.coerceIn(0f, 1f))
    shader.setFloatUniform("press", press.coerceIn(0f, 1f))
    shader.setFloatUniform("morph", morph.coerceIn(0f, 1f))
    shader.setFloatUniform("anchor", anchor.pivotFractionX, anchor.pivotFractionY)
    effect(RenderEffect.createRuntimeShaderEffect(shader.asAndroidRuntimeShader(), "content").asComposeRenderEffect())
}

private const val GlassRefractionShader = GlassSdfShader + NativeGlassRefractionFunctions + """
uniform shader content;
uniform float capturePadding;
uniform float height;
uniform float amount;
uniform float outerHeight;
uniform float outerAmount;
uniform float refractionOpacity;
uniform float refractionEdgeWidth;
uniform float depthEffect;
uniform float chromatic;
uniform float press;
uniform float morph;
uniform float2 anchor;
half4 nativeGlassSample(float2 coordinate, float radius) { return content.eval(coordinate); }
""" + NativeGlassSpectralFunctions + SupplementalGlassFunctions + """
half4 main(float2 coordinate) {
    float2 p = coordinate - capturePadding;
    float3 field = glassField(p, depthEffect * 0.5);
    float sd = field.x;
    if (sd > 0.0 || -sd >= max(height, outerHeight)) return content.eval(coordinate);
    // Keep the Glasmio silhouette for final coverage. Fade an anchored gel
    // lobe into the local optical field only while the menu is opening/closing.
    float neck = 4.0 * morph * (1.0 - morph);
    float seedRadius = min(size.x, size.y) * 0.24;
    float2 seed = clamp(size * anchor, float2(seedRadius), size - seedRadius);
    float seedDistance = length(p - seed) - seedRadius;
    float fused = glassSmoothMin(sd, seedDistance, seedRadius * neck);
    float innerDistance = nativeGlassDisplacement(mix(sd, fused, neck), 1.0 / max(height, 0.001), -amount);
    float2 displacement = field.yz * innerDistance;
    float edge = abs(innerDistance) / max(abs(amount), 0.0001);
    displacement += glassPressOffset(p - size * 0.5, size, press) * edge;
    half4 result = nativeGlassSample(coordinate + displacement, 0.0);
    if (chromatic > 0.001) {
        result = nativeGlassAberrate(coordinate + displacement,
            glassPrismalDispersion(displacement, p - size * 0.5, size * 0.5, chromatic, result), 0.0);
    }
    if (outerHeight > 0.0 && outerAmount != 0.0 && refractionOpacity > 0.0) {
        float outerDistance = nativeGlassDisplacement(sd, 1.0 / outerHeight, outerAmount);
        half4 outer = nativeGlassSample(coordinate + field.yz * outerDistance, 0.0);
        float weight = nativeGlassRefractionWeight(sd, -refractionEdgeWidth, 0.0, refractionOpacity);
        result = mix(result, outer, half(weight));
    }
    return glassDither(result, coordinate, chromatic);
}
"""
