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
import androidx.compose.ui.graphics.toArgb
import io.github.neoruaa.glasmio.glass.render.BackdropEffectScope
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.drawBackdrop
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
        refractionAmount = .25f + 9.5f * depth,
        refractionHeight = 5f + 13f * depth,
        dispersion = .06f + .90f * depth,
        specular = .07f + .32f * strength,
        diffusion = 2.7f - 1.45f * strength,
        tint = .22f - .10f * strength,
    )
}

@Immutable
internal data class ZeroGlassSettings(
    val enabled: Boolean = true,
    val amount: Float = 1f,
    val hdrEnabled: Boolean = true,
)

internal val LocalZeroGlassSettings = staticCompositionLocalOf { ZeroGlassSettings() }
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
    lensUnderlay: Color? = null,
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
    val gpuColorMatrix = remember { ColorMatrixColorFilter(ColorMatrix().apply { setToSaturation(1.12f) }) }
    val glass = when {
        !preferences.enabled -> Modifier.background(colors.surfaceElevated, shape)
        backdrop == null || !view.isHardwareAccelerated -> Modifier.background(colors.surfaceElevated, shape)
        else -> Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                blur((optics.diffusion * (1f - .87f * lensStrength)).dp.toPx())
                val blurred = renderEffect
                val applied = areShadersEligible && runCatching {
                    padding = maxOf(padding, 16.dp.toPx())
                    vibrancy(1.15f)
                    lens(
                        refractionHeight = (optics.refractionHeight + 12f * lensStrength).dp.toPx(),
                        refractionAmount = (optics.refractionAmount + 3f * lensStrength).dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = false,
                    )
                    balanceSampledLuminance(lightSurface, lensStrength, optics.dispersion, lensUnderlay)
                }.isSuccess
                if (!applied) {
                    renderEffect = blurred
                    colorFilter(gpuColorMatrix)
                }
            },
            onDrawSurface = { drawRect(tint) },
        )
    }
    val highlight = if (hdr) Color(1.05f + optics.specular, 1.02f + optics.specular * .8f, 1f + optics.specular * .6f,
        .19f + optics.specular * .64f, ColorSpaces.ExtendedSrgb)
        else colors.textPrimary.copy(alpha = .07f + optics.specular * .37f)
    Box(
        modifier.then(glass).clip(shape).then(if (!preferences.enabled) Modifier else Modifier.drawWithCache {
            val edge = shape.createOutline(size, layoutDirection, this)
            val brush = Brush.linearGradient(
                listOf(highlight, colors.borderSubtle, Color.Transparent).normalizeColorSpace(if (hdr) ColorSpaces.ExtendedSrgb else ColorSpaces.Srgb),
                start = Offset.Zero,
                end = Offset(size.width * .8f, size.height),
            )
            val stroke = Stroke(2.dp.toPx())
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
    lensUnderlay: Color?,
) {
    val shader = obtainRuntimeShader("zero_adaptive_luminance", ZERO_ADAPTIVE_LUMINANCE)
    shader.setFloatUniform("lightSurface", if (lightSurface) 1f else 0f)
    shader.setFloatUniform("amount", 1f - .75f * lensStrength)
    shader.setFloatUniform("extent", size.width, size.height)
    shader.setFloatUniform("capturePadding", padding)
    shader.setFloatUniform("lift", lensStrength)
    shader.setFloatUniform("dispersion", dispersion.dp.toPx())
    shader.asAndroidRuntimeShader().setColorUniform("lensUnderlay", (lensUnderlay ?: Color.Transparent).toArgb())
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
layout(color) uniform half4 lensUnderlay;
half4 main(float2 position) {
    float2 center = extent * 0.5 + capturePadding;
    float2 displacement = position - center;
    float2 normalized = displacement / max(extent * 0.5, float2(1.0));
    float rim = smoothstep(0.60, 1.10, length(normalized));
    float2 sampleAt = center + displacement * (1.0 - 0.20 * lift * (1.0 - rim));
    half4 sampleColor = content.eval(sampleAt);
    if (lift > 0.01 && rim > 0.001) {
        float2 spread = normalize(displacement) * (rim * dispersion * lift);
        half4 red = content.eval(sampleAt + spread);
        half4 blue = content.eval(sampleAt - spread);
        sampleColor.r = mix(sampleColor.r, red.r, 0.30 * min(sampleColor.a, red.a));
        sampleColor.b = mix(sampleColor.b, blue.b, 0.30 * min(sampleColor.a, blue.a));
    }
    // On the dock, the capture contains labels over a transparent plane. Fill behind the
    // refracted glyphs so the original, unwarped glyphs cannot show through underneath.
    float underlayCoverage = lensUnderlay.a * smoothstep(0.0, 0.52, lift);
    float remaining = (1.0 - sampleColor.a) * underlayCoverage;
    sampleColor += half4(lensUnderlay.rgb * remaining, remaining);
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