package me.rerere.zeroagent.ui.designsystem.glass

import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import android.os.Build
import android.graphics.BlendMode
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter as AndroidColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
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
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.graphics.graphicsLayer
import io.github.neoruaa.glasmio.glass.render.BackdropEffectScope
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.rememberSharedGlassBackdrop
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.blur
import io.github.neoruaa.glasmio.glass.render.effects.colorFilter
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
        refractionAmount = .15f + 18f * depth,
        refractionHeight = 2f + 14f * depth,
        dispersion = .04f + 2.2f * depth,
        specular = .025f + .72f * strength,
        diffusion = .35f + 11.65f * depth,
        tint = .07f - .045f * strength,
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
    combineWithParent: Boolean = false,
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
    val parent = LocalZeroGlassBackdrop.current
    GlasmioBackdropHost(
        sampledContentClipped = true,
        modifier = modifier,
        sampledContent = { sampledContent() },
        overlayContent = { backdrop ->
            val sample = if (combineWithParent && parent != null) rememberSharedGlassBackdrop(parent, backdrop) else backdrop
            CompositionLocalProvider(LocalZeroGlassBackdrop provides sample) { overlayContent() }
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
    castShadow: Boolean = false,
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
        !preferences.enabled -> if (clearLens) Modifier else Modifier.background(colors.surfaceElevated, shape)
        !canSample -> if (clearLens) Modifier else {
            Modifier.background(colors.surfaceElevated.copy(alpha = .48f + optics.tint), shape)
        }
        else -> Modifier.drawPlainBackdrop(
            backdrop = checkNotNull(backdrop),
            shape = { shape },
            effects = {
                if (!clearLens) blur(optics.diffusion.dp.toPx())
                val blurred = renderEffect
                val applied = areShadersEligible && runCatching {
                    padding = maxOf(padding, 24.dp.toPx())
                    renderEffect = null
                    if (!clearLens) {
                        val radius = optics.diffusion.dp.toPx()
                        val opacity = .16f + optics.specular * .16f
                        val translucent = AndroidColorMatrixColorFilter(AndroidColorMatrix().apply { setScale(1f, 1f, 1f, opacity) })
                        val soft = RenderEffect.createColorFilterEffect(translucent,
                            RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
                        val sharp = RenderEffect.createOffsetEffect(0f, 0f)
                        effect(RenderEffect.createBlendModeEffect(sharp, soft, BlendMode.SRC_OVER).asComposeRenderEffect())
                        vibrancy(1.03f + optics.specular * .18f)
                    }
                    val radius = when (val outline = shape.createOutline(size, layoutDirection, this)) {
                        is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
                        is Outline.Rectangle -> 0f
                        is Outline.Generic -> size.minDimension * .5f
                    }
                    applyGlassLens(lightSurface, lensStrength, optics, clearLens, radius)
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
    val shadow = if (castShadow && preferences.enabled) Modifier.shadow(
        elevation = 3.dp, shape = shape, clip = false,
        ambientColor = colors.textPrimary.copy(alpha = .12f),
        spotColor = colors.textPrimary.copy(alpha = .19f),
    ) else Modifier
    Box(
        modifier.then(shadow).graphicsLayer {
            this.shape = shape
            clip = true
        }.then(glass).then(if (!preferences.enabled || (clearLens && canSample && areShadersEligible)) Modifier else Modifier.drawWithCache {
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
private fun BackdropEffectScope.applyGlassLens(
    lightSurface: Boolean,
    lensStrength: Float,
    optics: ZeroGlassOptics,
    clearLens: Boolean,
    cornerRadius: Float,
) {
    val shader = obtainRuntimeShader("zero_crystal_lens", ZERO_ADAPTIVE_LUMINANCE)
    shader.setFloatUniform("lightSurface", if (lightSurface) 1f else 0f)
    shader.setFloatUniform("adaptation", if (clearLens) 0f else .28f)
    shader.setFloatUniform("extent", size.width, size.height)
    shader.setFloatUniform("cornerRadius", cornerRadius)
    shader.setFloatUniform("capturePadding", padding)
    shader.setFloatUniform("clearLens", if (clearLens) 1f else 0f)
    shader.setFloatUniform("magnification", if (clearLens) 1f + .15f * lensStrength else 1f)
    shader.setFloatUniform("wall", (if (clearLens) 8f else optics.refractionHeight).dp.toPx())
    shader.setFloatUniform("refraction", (if (clearLens) 4.25f * lensStrength else optics.refractionAmount).dp.toPx())
    shader.setFloatUniform("dispersion", (if (clearLens) .95f * lensStrength else optics.dispersion).dp.toPx())
    shader.setFloatUniform("specular", if (clearLens) .78f * lensStrength else optics.specular)
    shader.setFloatUniform("pixel", 1.dp.toPx())
    effect(RenderEffect.createRuntimeShaderEffect(shader.asAndroidRuntimeShader(), "content").asComposeRenderEffect())
}

internal const val ZERO_ADAPTIVE_LUMINANCE = """
uniform shader content;
uniform float lightSurface;
uniform float adaptation;
uniform float2 extent;
uniform float cornerRadius;
uniform float capturePadding;
uniform float magnification;
uniform float clearLens;
uniform float wall;
uniform float refraction;
uniform float dispersion;
uniform float specular;
uniform float pixel;

float sdRoundedBox(float2 position, float2 halfExtent, float radius) {
    float2 q = abs(position) - halfExtent + radius;
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
}

half4 main(float2 position) {
    float2 center = extent * 0.5 + capturePadding;
    float2 p = position - center;
    float2 bounds = max(extent * 0.5, float2(1.0));
    float radius = clamp(cornerRadius, 0.0, min(bounds.x, bounds.y));
    float distance = sdRoundedBox(p, bounds, radius);
    float mask = 1.0 - smoothstep(-1.0, 0.0, distance);
    if (mask <= 0.0) return half4(0.0);

    float2 q = abs(p) - (bounds - radius);
    float2 core = max(q, float2(0.0)) * sign(p);
    float2 n = length(core) > 0.001 ? normalize(core)
        : (q.x > q.y ? float2(sign(p.x), 0.0) : float2(0.0, sign(p.y)));
    float rim = 1.0 - smoothstep(0.0, max(1.0, wall), -distance);
    float radial = clamp(length(p / bounds), 0.0, 1.0);
    float sphere = sqrt(max(0.0, 1.0 - radial * radial));
    // A magnifier keeps its full power in the center and returns to unit sampling
    // at the glass edge. This prevents a second, pinched copy of a passing glyph.
    float opticalPower = mix(0.58 + 0.42 * sphere, (1.0 - rim) * (0.78 + 0.22 * sphere), clearLens);
    float2 sampleAt = center + p / mix(1.0, magnification, opticalPower);
    sampleAt -= n * refraction * rim * rim * mix(1.0, 0.18, clearLens);
    half4 color = content.eval(sampleAt);
    if (color.a <= 0.001) return color * half(mask);

    if (rim > 0.001) {
        float2 shift = n * (dispersion * rim * rim);
        half4 red = content.eval(sampleAt + shift);
        half4 blue = content.eval(sampleAt - shift);
        color.r = mix(color.r, red.r, 0.80 * min(color.a, red.a));
        color.b = mix(color.b, blue.b, 0.80 * min(color.a, blue.a));
    }
    half3 linear = toLinearSrgb(color.rgb / color.a);
    half luminance = dot(linear, half3(0.2126, 0.7152, 0.0722));
    half bright = smoothstep(0.22, 0.87, luminance);
    half dark = 1.0 - smoothstep(0.08, 0.60, luminance);
    linear = mix(linear * (1.0 - 0.37 * bright * adaptation),
        mix(linear, half3(0.85), 0.66 * dark * adaptation), lightSurface);

    float light = dot(n, float2(-0.55, -0.83));
    float outer = exp(-abs(distance + 1.10 * pixel) / (0.92 * pixel));
    float inner = exp(-abs(distance + 3.3 * pixel) / (1.3 * pixel));
    float key = pow(max(light, 0.0), 2.5) * outer;
    float bounce = pow(max(-light, 0.0), 1.55) * inner;
    float bend = clamp(n.x * 0.5 + 0.5, 0.0, 1.0);
    half3 spectral = mix(half3(0.30, 0.80, 0.88), half3(0.79, 0.42, 0.82), bend);
    linear += specular * (half3(0.98, 0.94, 0.84) * (0.65 * key + 0.16 * bounce)
        + spectral * (0.22 * rim * rim * inner));
    return half4(fromLinearSrgb(linear) * color.a, color.a) * half(mask);
}
"""