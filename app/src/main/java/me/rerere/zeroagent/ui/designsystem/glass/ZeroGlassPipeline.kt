package me.rerere.zeroagent.ui.designsystem.glass

import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import android.os.Build
import android.graphics.RenderEffect
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.lens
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
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.blur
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
        refractionAmount = .02f + 5.2f * depth,
        refractionHeight = 2f + 10f * depth,
        dispersion = 1f * depth,
        specular = .035f + .70f * depth,
        diffusion = .5f + 11.5f * strength * strength,
        tint = .055f - .03f * strength,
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

/** A route owns its source and overlays. Both inherit the same navigation transform. */
@Composable
fun ZeroGlassHost(
    modifier: Modifier = Modifier,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) {
    val menus = remember { ZeroMenuHost() }
    CompositionLocalProvider(LocalZeroMenuHost provides menus, LocalZeroGlassBackdrop provides null) {
        if (LocalZeroGlassSettings.current.enabled) {
            GlasmioBackdropHost(
                sampledContentClipped = true,
                modifier = modifier,
                sampledContent = { sampledContent() },
                overlayContent = { backdrop ->
                    CompositionLocalProvider(LocalZeroGlassBackdrop provides backdrop) {
                        overlayContent()
                        menus.Overlay()
                    }
                },
            )
        } else Box(modifier) {
            sampledContent()
            overlayContent()
            menus.Overlay()
        }
    }
}

/** A control records only its own track or glyphs, at native resolution, never its thumb. */
@Composable
internal fun ZeroControlLayer(
    modifier: Modifier,
    includePage: Boolean = false,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) {
    val page = LocalZeroGlassBackdrop.current
    val track = rememberLayerBackdrop()
    val source = if (includePage && page != null) rememberCombinedBackdrop(page, track) else track
    Box(modifier) {
        Box(Modifier.fillMaxSize().layerBackdrop(track), content = sampledContent)
        CompositionLocalProvider(LocalZeroGlassBackdrop provides source) { overlayContent() }
    }
}

internal fun glassMagnification(lift: Float) = 1f + .10f * lift.coerceIn(0f, 1f)

@Composable
fun ZeroGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = ContinuousCapsule,
    contentAlignment: Alignment = Alignment.Center,
    amountOverride: Float? = null,
    lensScale: Float = 0f,
    clearLens: Boolean = false,
    castShadow: Boolean = false,
    overText: Boolean = false,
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
    val glass = when {
        !preferences.enabled -> if (clearLens) Modifier else Modifier.background(colors.surfaceElevated, shape)
        !canSample -> if (clearLens) Modifier else Modifier.background(
            colors.surfaceElevated.copy(alpha = if (overText) .86f else .14f + optics.specular * .33f), shape,
        )
        else -> Modifier.drawPlainBackdrop(
            backdrop = checkNotNull(backdrop),
            shape = { shape },
            effects = {
                // Clamp at the consumer bounds. No second, sharp copy of the text is mixed in.
                if (!clearLens) blur((if (overText) 14f + optics.specular * 4f else optics.diffusion).dp.toPx())
                if (areShadersEligible && size.minDimension > 0f) {
                    if (!clearLens) vibrancy(1f + .14f * optics.specular)
                    lens(
                        refractionHeight = (when {
                            clearLens -> 5f
                            overText -> 8f + optics.specular * 5f
                            else -> optics.refractionHeight
                        }).dp.toPx().coerceAtMost(size.minDimension * .42f),
                        refractionAmount = (optics.refractionAmount * when {
                            clearLens -> .13f * lensStrength
                            overText -> .55f
                            else -> 1f
                        }).dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = optics.dispersion > .015f,
                        refractionOpacity = optics.dispersion,
                    )
                    val radius = when (val outline = shape.createOutline(size, layoutDirection, this)) {
                        is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
                        is Outline.Rectangle -> 0f
                        is Outline.Generic -> size.minDimension * .5f
                    }
                    applyGlassFinish(lightSurface, lensStrength, optics, clearLens, radius, hdr)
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
        }.then(glass).then(if (!preferences.enabled || (canSample && areShadersEligible)) Modifier else Modifier.drawWithCache {
            val edge = shape.createOutline(size, layoutDirection, this)
            val brush = Brush.linearGradient(
                listOf(highlight, Color.Transparent, highlight.copy(alpha = highlight.alpha * .45f)).normalizeColorSpace(if (hdr) ColorSpaces.ExtendedSrgb else ColorSpaces.Srgb),
                start = Offset.Zero,
                end = Offset(size.width * .8f, size.height),
            )
            val stroke = Stroke((.45f + optics.specular * 1.2f).dp.toPx())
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

// Only the local lens center changes scale. Glasmio owns all source-to-consumer transforms.
@RequiresApi(33)
private fun BackdropEffectScope.applyGlassFinish(
    lightSurface: Boolean, lift: Float, optics: ZeroGlassOptics, clear: Boolean, radius: Float, hdr: Boolean,
) {
    val shader = obtainRuntimeShader("zero_finish", ZERO_ADAPTIVE_LUMINANCE)
    shader.setFloatUniform("lightSurface", if (lightSurface) 1f else 0f)
    shader.setFloatUniform("adaptation", if (clear) 0f else .37f)
    shader.setFloatUniform("extent", size.width, size.height)
    shader.setFloatUniform("cornerRadius", radius)
    shader.setFloatUniform("magnification", if (clear) glassMagnification(lift) else 1f)
    val rim = if (clear) .42f + optics.specular * 1.2f else optics.specular
    shader.setFloatUniform("specular", rim * if (hdr) 1.65f else 1f)
    shader.setFloatUniform("pixel", density)
    effect(RenderEffect.createRuntimeShaderEffect(shader.asAndroidRuntimeShader(), "content").asComposeRenderEffect())
}

internal const val ZERO_ADAPTIVE_LUMINANCE = """
uniform shader content;
uniform float lightSurface, adaptation, cornerRadius, magnification, specular, pixel;
uniform float2 extent;

half4 main(float2 xy) {
    float2 bounds = extent * 0.5;
    float2 p = xy - bounds;
    float2 q = abs(p) - bounds + cornerRadius;
    float2 outside = max(q, float2(0.0));
    float sd = length(outside) + min(max(q.x, q.y), 0.0) - cornerRadius;
    if (sd >= 0.0) return half4(0.0);
    float2 normal = length(outside) > 0.001 ? normalize(outside) * sign(p)
        : (q.x > q.y ? float2(sign(p.x), 0.0) : float2(0.0, sign(p.y)));
    float power = smoothstep(0.0, min(7.0 * pixel, min(bounds.x, bounds.y)), -sd);
    half4 c = content.eval(bounds + p / mix(1.0, magnification, power));
    float mask = 1.0 - smoothstep(-1.0, 0.0, sd);
    if (c.a <= 0.001) return half4(0.0);
    half3 linear = toLinearSrgb(c.rgb / c.a);
    half lum = dot(linear, half3(0.2126, 0.7152, 0.0722));
    linear = mix(linear * (1.0 - adaptation * smoothstep(0.12, 0.80, lum)),
        mix(linear, half3(0.92), adaptation * (1.0 - smoothstep(0.10, 0.6, lum))), lightSurface);
    float light = dot(normal, float2(-0.56, -0.83));
    float key = pow(max(0.0, light), 2.6) * exp(-abs(sd / pixel + 0.66) / 0.46);
    float bounce = pow(max(0.0, -light), 1.7) * exp(-abs(sd / pixel + 1.15) / 0.62);
    linear += specular * (half3(1.15, 1.20, 1.28) * key + half3(0.51, 0.45, 0.39) * bounce);
    return half4(fromLinearSrgb(linear) * c.a, c.a) * half(mask);
}
"""
