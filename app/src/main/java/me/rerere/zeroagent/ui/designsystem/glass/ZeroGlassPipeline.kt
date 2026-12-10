package me.rerere.zeroagent.ui.designsystem.glass

import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import android.os.Build
import android.graphics.RenderEffect
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import com.kyant.capsule.ContinuousCapsule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorMatrixColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import io.github.neoruaa.glasmio.glass.render.asAndroidRuntimeShader
import io.github.neoruaa.glasmio.glass.render.effects.effect
import androidx.compose.ui.graphics.luminance
import io.github.neoruaa.glasmio.glass.render.BackdropEffectScope
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.blur
import io.github.neoruaa.glasmio.glass.render.effects.colorFilter
import io.github.neoruaa.glasmio.glass.render.effects.lens
import io.github.neoruaa.glasmio.glass.render.effects.vibrancy
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.display.supportsZeroHdr

internal enum class ZeroGlassTier(val number: Int) {
    GpuBlur(1), Agsl(2), WideGamut(3), HdrAware(4),
}

internal fun zeroGlassTier(sdk: Int, shadersAvailable: Boolean = true): ZeroGlassTier = when {
    sdk < 33 || !shadersAvailable -> ZeroGlassTier.GpuBlur
    sdk < 35 -> ZeroGlassTier.Agsl
    sdk < 36 -> ZeroGlassTier.WideGamut
    else -> ZeroGlassTier.HdrAware
}

@Immutable
internal data class ZeroGlassOptics(
    val refractionAmount: Float,
    val refractionHeight: Float,
    val dispersion: Float,
    val specular: Float,
    val diffusion: Float,
    val tint: Float,
)

internal fun zeroGlassOptics(value: Float): ZeroGlassOptics {
    val strength = if (value.isFinite()) value.coerceIn(0f, 1f) else 1f
    val depth = strength * (.6f + .4f * strength)
    return ZeroGlassOptics(
        refractionAmount = .15f + 17f * depth,
        refractionHeight = 2f + 20f * depth,
        dispersion = .04f + 1.35f * depth,
        specular = .02f + .55f * strength,
        diffusion = 3.6f - 3.15f * strength,
        tint = .16f - .08f * strength,
    )
}

@Immutable
internal data class ZeroGlassSettings(
    val enabled: Boolean = true,
    val amount: Float = 1f,
    val hdrEnabled: Boolean = true,
)

internal val LocalZeroGlassSettings = compositionLocalOf { ZeroGlassSettings() }
internal val LocalZeroGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }
internal val LocalZeroHdrDisplayOverride = staticCompositionLocalOf<Boolean?> { null }

@Composable
internal fun zeroGlassHdrActive(): Boolean {
    val hdrDisplay = LocalZeroHdrDisplayOverride.current ?: (LocalView.current.display?.isHdr == true)
    return LocalZeroGlassSettings.current.hdrEnabled && supportsZeroHdr(Build.VERSION.SDK_INT, hdrDisplay)
}

/** Fade the top of a scrolling backdrop without recording a second copy of the list. */
@Composable
internal fun Modifier.zeroGlassTopBlur(): Modifier {
    val backdrop = LocalZeroGlassBackdrop.current ?: return this
    if (Build.VERSION.SDK_INT < 33 || !LocalView.current.isHardwareAccelerated) return this
    return progressiveBlurBackdrop(backdrop, progress = 1f, maxRadius = 20.dp)
}

/** Only content underneath the controls is recorded. Controls consume this recording as siblings. */
@Composable
fun ZeroGlassHost(
    modifier: Modifier = Modifier,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) {
    if (!LocalZeroGlassSettings.current.enabled) {
        Box(modifier) {
            sampledContent()
            overlayContent()
        }
        return
    }
    GlasmioBackdropHost(
        sampledContentClipped = true,
        modifier = modifier,
        sampledContent = { sampledContent() },
        overlayContent = { backdrop ->
            CompositionLocalProvider(LocalZeroGlassBackdrop provides backdrop) { overlayContent() }
        },
    )
}

@Composable
fun ZeroGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = ContinuousCapsule,
    contentAlignment: Alignment = Alignment.Center,
    amountOverride: Float? = null,
    lensScale: Float = 0f,
    clearLens: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val preferences = LocalZeroGlassSettings.current
    val backdrop = LocalZeroGlassBackdrop.current
    val colors = ZeroTheme.colors
    val view = LocalView.current
    val hdr = zeroGlassHdrActive()
    val optics = zeroGlassOptics(amountOverride ?: preferences.amount)
    val sdk = Build.VERSION.SDK_INT
    val areShadersEligible = zeroGlassTier(sdk) != ZeroGlassTier.GpuBlur
    val lensStrength = lensScale.coerceIn(0f, 1f)
    val tint = colors.surfaceElevated.copy(alpha = optics.tint * (1f - .72f * lensStrength))
    val lightSurface = colors.surfaceElevated.luminance() > .5f
    val canSample = backdrop != null && view.isHardwareAccelerated
    val gpuColorMatrix = remember { ColorMatrixColorFilter(ColorMatrix().apply { setToSaturation(1.12f) }) }
    val glass = when {
        !preferences.enabled -> Modifier.background(colors.surfaceElevated, shape)
        !canSample -> if (clearLens) Modifier else {
            Modifier.background(colors.surfaceElevated.copy(alpha = .64f + optics.tint), shape)
        }
        else -> Modifier.drawPlainBackdrop(
            backdrop = checkNotNull(backdrop),
            shape = { shape },
            effects = {
                if (!clearLens || !areShadersEligible) {
                    blur((optics.diffusion * (1f - .87f * lensStrength)).dp.toPx())
                }
                val blurred = renderEffect
                val applied = areShadersEligible && runCatching {
                    padding = maxOf(padding, 22.dp.toPx())
                    if (!clearLens) {
                        vibrancy(1.04f + optics.specular * .25f)
                        lens(
                            refractionHeight = (optics.refractionHeight + 12f * lensStrength).dp.toPx(),
                            refractionAmount = (optics.refractionAmount + 3f * lensStrength).dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = false,
                        )
                    }
                    balanceSampledLuminance(
                        lightSurface, lensStrength, optics.dispersion, optics.specular, clearLens,
                    )
                }.isSuccess
                if (!applied) {
                    renderEffect = blurred
                    if (!clearLens) colorFilter(gpuColorMatrix)
                }
            },
            onDrawSurface = { if (!clearLens) drawRect(tint) },
        )
    }
    val highlight = if (hdr) Color(1.05f + optics.specular, 1.02f + optics.specular * .8f, 1f + optics.specular * .6f,
        .19f + optics.specular * .64f, ColorSpaces.ExtendedSrgb)
        else colors.textPrimary.copy(alpha = .045f + optics.specular * .66f)
    Box(
        modifier.then(glass).clip(shape).then(if (!preferences.enabled) Modifier else Modifier.drawWithCache {
            val edge = shape.createOutline(size, layoutDirection, this)
            val brush = Brush.linearGradient(
                listOf(highlight, colors.borderSubtle, Color.Transparent).normalizeColorSpace(if (hdr) ColorSpaces.ExtendedSrgb else ColorSpaces.Srgb),
                start = Offset.Zero,
                end = Offset(size.width * .8f, size.height),
            )
            val stroke = Stroke((1f + optics.specular * 2.2f).dp.toPx())
            onDrawWithContent {
                drawContent()
                when (edge) {
                    is Outline.Generic -> drawPath(edge.path, brush, style = stroke)
                    is Outline.Rectangle -> drawRect(brush, edge.rect.topLeft, edge.rect.size, style = stroke)
                    is Outline.Rounded -> drawRoundRect(
                        brush, Offset(edge.roundRect.left, edge.roundRect.top), Size(edge.roundRect.width, edge.roundRect.height),
                        edge.roundRect.topLeftCornerRadius, style = stroke,
                    )
                }
            }
        }),
        contentAlignment = contentAlignment,
        content = content,
    )
}

// Apply the same contrast decision used by an adaptive luminance probe, directly to the
// sampled pixels. The effect stays on the GPU and shares Glasmio's existing backdrop.
@RequiresApi(33)
private fun BackdropEffectScope.balanceSampledLuminance(
    lightSurface: Boolean,
    lensStrength: Float,
    dispersion: Float,
    specular: Float,
    clearLens: Boolean,
) {
    val shader = obtainRuntimeShader("zero_adaptive_luminance", ZERO_ADAPTIVE_LUMINANCE)
    shader.setFloatUniform("lightSurface", if (lightSurface) 1f else 0f)
    shader.setFloatUniform("amount", if (clearLens) 0f else .55f + specular * .4f)
    shader.setFloatUniform("extent", size.width, size.height)
    shader.setFloatUniform("capturePadding", padding)
    shader.setFloatUniform("lift", lensStrength)
    shader.setFloatUniform("dispersion", dispersion.dp.toPx())
    shader.setFloatUniform("specular", specular)
    val correction = RenderEffect.createRuntimeShaderEffect(shader.asAndroidRuntimeShader(), "content")
    effect(correction.asComposeRenderEffect())
}

internal const val ZERO_ADAPTIVE_LUMINANCE = """
uniform shader content;
uniform float lightSurface;
uniform float amount;
uniform float2 extent;
uniform float capturePadding;
uniform float lift;
uniform float dispersion;
uniform float specular;
half4 main(float2 position) {
    float2 center = extent * 0.5 + capturePadding;
    float2 displacement = position - center;
    float2 halfExtent = max(extent * 0.5, float2(1.0));
    float2 normalized = displacement / halfExtent;
    float radius = min(halfExtent.x, halfExtent.y);
    float2 rounded = abs(displacement) - (halfExtent - float2(radius));
    float signedDistance = length(max(rounded, float2(0.0))) + min(max(rounded.x, rounded.y), 0.0) - radius;
    float rim = smoothstep(-0.34, 0.02, signedDistance / radius);
    float magnification = lift * mix(0.08, 0.15, specular);
    float2 sampleAt = center + displacement * (1.0 - magnification * (1.0 - rim));
    half4 sampleColor = content.eval(sampleAt);
    if (rim > 0.001) {
        float2 spread = displacement / max(length(displacement), 1.0) * (rim * dispersion);
        half4 red = content.eval(sampleAt + spread);
        half4 blue = content.eval(sampleAt - spread);
        sampleColor.r = mix(sampleColor.r, red.r, 0.58 * min(sampleColor.a, red.a));
        sampleColor.b = mix(sampleColor.b, blue.b, 0.58 * min(sampleColor.a, blue.a));
        float rimLight = smoothstep(0.25, 0.98, rim) * specular;
        float edgeAngle = clamp(dot(normalized, float2(0.36, -0.64)) + 0.34, 0.0, 1.0);
        half3 reflection = mix(half3(0.64, 0.47, 0.94), half3(0.55, 0.92, 0.89), edgeAngle);
        sampleColor.rgb = mix(sampleColor.rgb, reflection * sampleColor.a, rimLight * edgeAngle * 0.24);
    }
    half alpha = sampleColor.a;
    if (alpha <= 0.001) return sampleColor;
    half3 linear = toLinearSrgb(sampleColor.rgb / alpha);
    half luminance = dot(linear, half3(0.2126, 0.7152, 0.0722));
    half bright = smoothstep(0.20, 0.85, luminance);
    half dark = 1.0 - smoothstep(0.08, 0.55, luminance);
    half3 contrasted = mix(linear * (1.0 - 0.40 * bright * amount),
        mix(linear, half3(0.82), 0.40 * dark * amount), lightSurface);
    return half4(fromLinearSrgb(contrasted) * alpha, alpha);
}
"""