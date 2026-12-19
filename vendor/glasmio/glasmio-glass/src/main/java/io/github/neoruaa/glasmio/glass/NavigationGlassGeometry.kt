package io.github.neoruaa.glasmio.glass

import io.github.neoruaa.glasmio.core.normalizeGlassIntensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Native control/panel measurements expressed in points before host-density conversion. */
internal data class NavigationGlassGeometryProfile(
    val blurRadius: Float,
    val innerHeight: Float,
    val innerAmount: Float,
    val outerHeight: Float,
    val outerAmount: Float,
    val captureScale: Float,
    val mainBlurDistance0: Float,
    val mainBlurAlpha0: Float,
    val mainBlurAlpha1: Float,
    val textCoverage: Float = 0f,
    val intensity: Float,
)

/** Heights, including animated overrides, stay inside 38.5% of the local radius. */
internal fun glassWallLimit(shortSide: Float): Float = shortSide.coerceAtLeast(0f) * .1925f

internal fun glassWallScale(strength: Float): Float = io.github.neoruaa.glasmio.core.glassOptics(strength).wall
internal fun glassTravelScale(strength: Float): Float = io.github.neoruaa.glasmio.core.glassOptics(strength).travel

/**
 * Bounded interpolation through the measured 50, 150 and 200 pt UIKit/SwiftUI specimens.
 * This is a portable calibration, not a claim that these expressions are Apple's private code.
 */
internal fun navigationGlassGeometryProfile(
    minimumDimension: Float,
    material: NavigationGlassMaterial? = null,
    intensity: Float,
): NavigationGlassGeometryProfile {
    val extent = minimumDimension.takeIf { it.isFinite() && it > 0f } ?: 50f
    val scale = navigationGlassCaptureScale(extent)
    // All native and transitioning materials share the same wall limit.
    // A Regular panel can sit across two bubbles. Bound the optical travel by
    // its bevel so the same line cannot reappear as a second strip at the rim.
    val strength = normalizeGlassIntensity(intensity)
    val wallLimit = glassWallLimit(extent)
    return if (material == NavigationGlassMaterial.Clear) {
        // Native refraction opacity gates only the second outer ray. Clear's inner ray
        // remains active at opacity zero, matching its observed magnified edge.
        // Keep rays within the opposite edge, even on a compact 28 pt circle.
        // Depth and travel are in points. The capture node applies density once.
        val depth = min(wallLimit, 24f) * glassWallScale(strength)
        val travel = min(extent * .92f, 51f) * glassTravelScale(strength)
        NavigationGlassGeometryProfile(io.github.neoruaa.glasmio.core.glassOptics(strength).frost, depth, travel, min(depth, 6.75f),
            min(extent * .3f, 10.75f) * glassTravelScale(strength), scale, -extent * .5f, 1f, .5f, intensity = strength)
    } else {
        // The bounded 64..160 calibration matches all measured 50/150/200 pt specimens;
        // it is shared with the native shadow profile, not a recovered CPU chooser.
        val sizeProgress = navigationGlassSizeProgress(extent)
        // The native size gate reaches zero below 64 pt. A label inside a 28 pt
        // name plate or 48 pt input must not sample the unfiltered source there.
        // Use Glasmio's existing AIR distance weights: a Regular centre, with a
        // narrow transition to the Clear optical radius at the inner rim.
        val text = material == NavigationGlassMaterial.RegularSmall ||
            material == NavigationGlassMaterial.RegularMedium
        NavigationGlassGeometryProfile(
            5f, min(wallLimit, 20f) * glassWallScale(strength), min(wallLimit, 16f) * glassTravelScale(strength),
            min(wallLimit, 16f) * glassWallScale(strength), min(wallLimit, 10f) * glassTravelScale(strength), scale,
            mainBlurDistance0 = if (text) -min(6f, extent * .5f) else -extent * .5f,
            mainBlurAlpha0 = if (text) 1f else .8f * sizeProgress,
            mainBlurAlpha1 = if (text) .75f / 5f else .4f * sizeProgress,
            textCoverage = if (text) 1f else 0f,
            intensity = strength,
        )
    }
}

/** The native minimum-distance size gate corresponds to half the shorter rectangular edge. */
internal fun navigationGlassUsesLargeFace(minimumDimension: Float): Boolean = minimumDimension > 128f

internal fun navigationGlassSizeProgress(minimumDimension: Float): Float =
    ((minimumDimension.takeIf { it.isFinite() } ?: 50f) - 64f).div(96f).coerceIn(0f, 1f)

/** Morph interpolation is separate from the measured endpoint profile construction. */
internal fun navigationGlassMorphProfile(
    minimumDimension: Float,
    source: NavigationGlassMaterial?,
    target: NavigationGlassMaterial?,
    progress: Float,
    intensity: Float,
): NavigationGlassGeometryProfile {
    val from = navigationGlassGeometryProfile(minimumDimension, source, intensity)
    val to = navigationGlassGeometryProfile(minimumDimension, target, intensity)
    val t = progress.coerceIn(0f, 1f)
    fun mix(a: Float, b: Float) = a + (b - a) * t
    return NavigationGlassGeometryProfile(mix(from.blurRadius, to.blurRadius), mix(from.innerHeight, to.innerHeight),
        mix(from.innerAmount, to.innerAmount), mix(from.outerHeight, to.outerHeight), mix(from.outerAmount, to.outerAmount),
        mix(from.captureScale, to.captureScale), mix(from.mainBlurDistance0, to.mainBlurDistance0),
        mix(from.mainBlurAlpha0, to.mainBlurAlpha0), mix(from.mainBlurAlpha1, to.mainBlurAlpha1),
        mix(from.textCoverage, to.textCoverage), intensity = from.intensity)
}

/** Scalar policy used by the capture node without allocating a profile on each frame. */
internal fun navigationGlassCaptureScale(minimumDimension: Float): Float =
    if (minimumDimension.isFinite() && minimumDimension > 0f) (50f / minimumDimension).coerceIn(.25f, .5f) else .5f

internal fun navigationGlassMipSupport(maximumLod: Float): Float = 4.5f * (2f.pow(ceil(maximumLod)) - 1f)

/** Expand the capture without changing the phase of the anchor's native mip pyramid. */
internal fun alignNavigationGlassCapture(
    viewport: Rect,
    anchorOrigin: Offset,
    padding: Float,
    scale: Float,
    maximumLod: Float,
): Rect {
    val origin = anchorOrigin - Offset(padding / scale, padding / scale)
    val stride = 2f.pow(ceil(maximumLod)) / scale
    return Rect(
        origin.x + floor((viewport.left - origin.x) / stride) * stride,
        origin.y + floor((viewport.top - origin.y) / stride) * stride,
        viewport.right,
        viewport.bottom,
    )
}
