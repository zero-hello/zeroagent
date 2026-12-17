package io.github.neoruaa.glasmio.glass.render.optics

/**
 * Scalar transfer recovered from iOS 27 QuartzCore's glass_background_{sdf_,}r AIR.
 * Coordinates, inverse heights and signed amplitudes use the same effect-texture units.
 */
internal const val NativeGlassRefractionFunctions = """
float nativeGlassDisplacement(float signedDistance, float inverseHeight, float signedAmount) {
    float u = clamp(-signedDistance * inverseHeight, 0.0, 1.0);
    return signedAmount * (1.0 - clamp(sqrt(u * (2.0 - u)), 0.0, 1.0));
}
float2 nativeGlassDisplacementNormal(float2 gradient, float4 displacementMatrix) {
    return float2(dot(gradient, displacementMatrix.xy), dot(gradient, displacementMatrix.zw));
}
float nativeGlassRefractionWeight(float signedDistance, float threshold0, float threshold1, float opacity) {
    float width = threshold1 - threshold0;
    float progress = width != 0.0 ? clamp((signedDistance - threshold0) / width, 0.0, 1.0)
        : step(threshold1, signedDistance);
    return opacity * progress;
}
float2 nativeGlassAberrationNormal(float2 gradient, float4 matrix, float2 direction) {
    return float2(
        dot(float2(dot(matrix.zw, direction), direction.x * matrix.w - direction.y * matrix.z), gradient),
        dot(float2(dot(matrix.xy, direction), direction.x * matrix.y - direction.y * matrix.x), gradient)
    );
}
"""

/** The caller supplies nativeGlassSample(coordinate, radius) for its source-filter graph. */
internal const val NativeGlassSpectralFunctions = """
// Keep the refracted coordinate and premultiplied alpha identical for all channels.
half4 nativeGlassAberrate(float2 coordinate, float2 delta, float radius) {
    return nativeGlassSample(coordinate, radius);
}
"""

/** Explicit custom control optics retained independently of the recovered material defaults. */
internal const val CustomGlassChromaticFunctions = """
float2 customGlassChromaticVector(float2 displacement, float2 point, float2 halfExtent) {
    float crossTerm = clamp(point.x * point.y / max(halfExtent.x * halfExtent.y, 0.0001), -1.0, 1.0);
    return displacement * crossTerm;
}
"""
