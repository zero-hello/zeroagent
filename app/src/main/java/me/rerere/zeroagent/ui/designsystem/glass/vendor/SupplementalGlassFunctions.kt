/*
 * Prismal adaptations: Copyright (c) 2026 Saurav Sajeev, MIT.
 * LiquidGlass adaptations: Apache-2.0. See SOURCE_NOTICE.md.
 */
package me.rerere.zeroagent.ui.designsystem.glass.vendor

internal const val SupplementalGlassFunctions = """
// PrismalAGSL: rect_refraction_dispersion.agsl and PrismalAdaptiveLuminance.kt.
// Scale the original corner weighting using Rec.709 luminance from the prefiltered source.
float2 glassPrismalDispersion(float2 displacement, float2 centered, float2 halfSize,
                              float intensity, half4 backing) {
    float cornerWeight = (centered.x * centered.y) / max(halfSize.x * halfSize.y, 0.0001);
    float3 rgb = float3(backing.rgb) / max(float(backing.a), 0.0001);
    float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    float glare = mix(1.0, 0.55, smoothstep(0.52, 0.95, luma));
    return displacement * intensity * clamp(cornerWeight, -1.0, 1.0) * glare;
}

// LiquidGlass: LiquidGlassShaders.kt. Size-relative press falloff stays stable across DPI.
float glassSmoothMin(float a, float b, float k) {
    float kk = max(k, 0.0001);
    float h = clamp(0.5 + 0.5 * (b - a) / kk, 0.0, 1.0);
    return mix(b, a, h) - kk * h * (1.0 - h);
}

float2 glassPressOffset(float2 toPress, float2 size, float press) {
    float2 uv = toPress / max(size * 0.5, 1.0);
    float falloff = exp(-dot(uv, uv));
    return -toPress * (press * 0.08 * falloff);
}

half4 glassDither(half4 color, float2 p, float strength) {
    float noise = fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
    color.rgb = max(color.rgb + half3(noise * strength / 255.0) * color.a, half3(0.0));
    return color;
}
"""
