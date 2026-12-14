/*
 * Copyright 2026 Glasmio contributors
 * SPDX-License-Identifier: Apache-2.0
 * Adapted from NEORUAA/Glasmio at 4e40d2b5a7a8208653ff3920432d6e471f72fdc7.
 * The cap, three independent rays and directional Schlick response are ZeroAgent changes.
 */
package me.rerere.zeroagent.ui.designsystem.glass.vendor

internal const val NativeGlassRefractionFunctions = """
// z(u) = (1 - u^3)^(1/3). Both derivatives of the height vanish at the flat face.
// Return height and -dz/du, using the analytic derivative instead of neighbouring taps.
float2 glassHeightSlope(float sd, float bevel) {
    float u = clamp(1.0 + sd / max(bevel, 0.001), 0.0, 1.0);
    float z = pow(max(1.0 - u * u * u, 0.000001), 1.0 / 3.0);
    return float2(z, u * u / max(z * z, 0.0001));
}

// Snell's law in vector form. Trace from air into the cap to the common sample plane.
float2 glassSnell(float3 n, float ior, float depth) {
    float eta = 1.0 / ior;
    float cosT = sqrt(max(0.0, 1.0 - eta * eta * (1.0 - n.z * n.z)));
    float3 transmitted = float3(0.0, 0.0, -eta) + (eta * n.z - cosT) * n;
    return transmitted.xy * (depth / max(-transmitted.z, 0.001));
}

float glassSchlick(float cosI, float ior) {
    float f = (ior - 1.0) / (ior + 1.0);
    float q = clamp(1.0 - cosI, 0.0, 1.0);
    return f * f + (1.0 - f * f) * q * q * q * q * q;
}

// Parallel and antiparallel light lobes, gated by the distance in physical pixels.
// The support stays between 1.1 and 1.35 px even at xxxhdpi. No dp conversion here.
float glassCaustic(float sd, float3 n, float2 direction, float force, float ior) {
    float widthPx = 1.1 + 0.25 * force;
    float focus = 1.0 - smoothstep(0.0, widthPx, abs(sd));
    float alignment = dot(glassUnit(n.xy), direction);
    float key = max(alignment, 0.0);
    float fill = max(-alignment, 0.0);
    float lobes = key * key * key + 0.72 * fill * fill * fill;
    return focus * lobes * (0.34 + 0.66 * glassSchlick(n.z, ior)) * (1.0 + 0.35 * force);
}
"""

/** Unpremultiply before separating channels. The transmitted green ray owns coverage. */
internal const val NativeGlassSpectralFunctions = """
float3 nativeGlassStraightColor(half4 color) {
    return float3(color.rgb) / max(float(color.a), 0.000001);
}
half4 glassSpectrum(half4 red, half4 green, half4 blue) {
    float3 rgb = nativeGlassStraightColor(green);
    if (red.a > 0.0001) rgb.r = nativeGlassStraightColor(red).r;
    if (blue.a > 0.0001) rgb.b = nativeGlassStraightColor(blue).b;
    return half4(rgb * float(green.a), float(green.a));
}
"""
