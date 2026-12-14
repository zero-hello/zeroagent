/*
 * Prismal adaptations: Copyright (c) 2026 Saurav Sajeev, MIT.
 * LiquidGlass adaptations: Apache-2.0. See SOURCE_NOTICE.md.
 */
package me.rerere.zeroagent.ui.designsystem.glass.vendor

internal const val SupplementalGlassFunctions = """
// Prismal's corner weighting and Rec.709 glare response vary the Abbe spread, never its sign.
float glassPrismalSpread(float2 centered, float2 halfSize, half4 backing) {
    float corner = abs(centered.x * centered.y) / max(halfSize.x * halfSize.y, 0.0001);
    float3 rgb = float3(backing.rgb) / max(float(backing.a), 0.0001);
    float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    return mix(0.72, 1.0, clamp(corner, 0.0, 1.0)) * mix(1.0, 0.55, smoothstep(0.52, 0.95, luma));
}

// A bright glyph behind light ink (or a dark one behind dark ink) can otherwise be
// mistaken for a second label at minimum frost. Roll off that end of the luminance
// range, preserving the sampled hue, alpha and curved outer edge. No extra image tap.
half4 glassReadingContrast(half4 source, float sd, float polarity) {
    if (polarity == 0.0 || source.a <= 0.0001) return source;
    float3 rgb = nativeGlassStraightColor(source);
    float3 ink = polarity > 0.0 ? rgb : 1.0 - rgb;
    float y = dot(ink, float3(0.2126, 0.7152, 0.0722));
    float chroma = max(max(ink.r, ink.g), ink.b) - min(min(ink.r, ink.g), ink.b);
    float knee = 0.175 + 0.19 * smoothstep(0.06, 0.42, chroma);
    float excess = max(y - knee, 0.0);
    float shoulder = excess / (1.0 + 14.0 * excess);
    float gain = (y - excess + shoulder) / max(y, 0.0001);
    ink *= mix(1.0, gain, smoothstep(0.5, 6.0, -sd));
    return half4(half3(polarity > 0.0 ? ink : 1.0 - ink) * source.a, source.a);
}

// LiquidGlass's polynomial smin. Differentiate the same blend so the neck also bends rays.
float3 glassSmoothMin(float3 a, float3 b, float k) {
    float h = clamp(0.5 + 0.5 * (b.x - a.x) / max(k, 0.0001), 0.0, 1.0);
    float d = mix(b.x, a.x, h) - k * h * (1.0 - h);
    return float3(d, glassUnit(mix(b.yz, a.yz, h)));
}

// Derivatives of a Gaussian gel cap and a damped, travelling wave. All radii are local.
float2 glassTouchSlope(float2 toPress, float radius, float force, float wave, float2 speed) {
    float2 uv = toPress / max(radius, 1.0);
    float d = length(uv);
    float falloff = exp(-dot(uv, uv));
    float front = d - 1.9 * wave;
    float ripple = front * exp(-22.0 * front * front) * (1.0 - wave) * 1.75;
    return (uv * 0.55 - speed * 0.23) * force * falloff + glassUnit(uv) * ripple;
}

half4 glassDither(half4 color, float2 p, float strength) {
    float noise = fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
    color.rgb = max(color.rgb + half3(noise * strength / 255.0) * color.a, half3(0.0));
    return color;
}
"""
