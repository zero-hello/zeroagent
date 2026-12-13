package me.rerere.zeroagent.ui.designsystem.glass

import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import android.os.Build
import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import com.kyant.capsule.ContinuousCapsule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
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

enum class GlassMaterial { Clear, Regular }

enum class GlassRole(val material: GlassMaterial, val minBlur: Float, val maxBlur: Float, val bevel: Float, val zoom: Float = 1f) {
    Dock(GlassMaterial.Clear, 10f, 12f, 10f),
    Button(GlassMaterial.Clear, 4f, 8f, 6f),
    DockLens(GlassMaterial.Clear, 0f, 0f, 7f, 1.10f),
    Thumb(GlassMaterial.Clear, 0f, 0f, 4f, 1.12f),
    Composer(GlassMaterial.Regular, 14f, 17f, 10f),
    Header(GlassMaterial.Regular, 12f, 14f, 8f),
    Menu(GlassMaterial.Regular, 14f, 16f, 10f),
    Preview(GlassMaterial.Clear, 4f, 14f, 10f),
    PreviewRegular(GlassMaterial.Regular, 4f, 14f, 10f),
}

internal data class ZeroGlassOptics(
    val degree: Float, val refractionAmount: Float, val refractionHeight: Float,
    val dispersion: Float, val specular: Float, val diffusion: Float, val tint: Float,
    val magnification: Float, val index: Float, val press: Float,
)

internal fun zeroGlassOptics(value: Float, role: GlassRole = GlassRole.Preview, lift: Float = 0f,
                             lightSurface: Boolean = false): ZeroGlassOptics {
    val d = if (value.isFinite()) value.coerceIn(0f, 1f) else 1f
    val pressure = if (lift.isFinite()) lift.coerceIn(0f, 1f) else 0f
    val lens = role.zoom > 1f
    val absorption = when {
        lens -> 0f
        lightSurface -> .058f
        role.material == GlassMaterial.Regular -> .052f
        else -> .034f
    }
    return ZeroGlassOptics(
        degree = d, refractionAmount = (.04f + (if (lens) 2.6f else 10.5f) * d),
        refractionHeight = role.bevel * (.32f + .68f * d), dispersion = .14f * d,
        specular = .035f + .95f * d, diffusion = role.minBlur + (role.maxBlur - role.minBlur) * d,
        tint = absorption * (1f - .42f * d), magnification = 1f + (role.zoom - 1f) * pressure,
        index = 1.33f + .19f * d, press = pressure,
    )
}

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

// Only the overlay receives a Backdrop. Deferred controls keep their list-owned state, but
// compose as siblings of the capture, so that their RenderNodes cannot feed themselves.
private class ForegroundSlots {
    val entries = mutableStateListOf<State<@Composable BoxScope.() -> Unit>>()
}
private val LocalSlots = staticCompositionLocalOf<ForegroundSlots?> { null }

@Composable
internal fun BoxScope.ZeroForeground(content: @Composable BoxScope.() -> Unit) {
    val slots = LocalSlots.current ?: return content()
    val current = rememberUpdatedState(content)
    DisposableEffect(slots) {
        slots.entries.add(current)
        onDispose { slots.entries.remove(current) }
    }
}

@Composable
fun ZeroGlassHost(
    modifier: Modifier = Modifier,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) {
    val menus = remember { ZeroMenuHost() }
    val slots = remember { ForegroundSlots() }
    val source = rememberLayerBackdrop()
    val enabled = LocalZeroGlassSettings.current.enabled
    CompositionLocalProvider(LocalZeroMenuHost provides menus) {
        // Glasmio LayerBackdrop uses consumer.transformFrom(source), including fractional
        // parent transforms. Never apply an additional window offset or inverse press scale.
        Box(modifier.graphicsLayer { clip = false }) {
            CompositionLocalProvider(LocalZeroGlassBackdrop provides null, LocalSlots provides slots) {
                val capture = if (enabled) Modifier.layerBackdrop(source, reuseContent = true) else Modifier
                Box(Modifier.fillMaxSize().then(capture), content = sampledContent)
            }
            CompositionLocalProvider(LocalZeroGlassBackdrop provides source.takeIf { enabled }, LocalSlots provides null) {
                Box(Modifier.matchParentSize()) {
                    slots.entries.forEach { entry -> androidx.compose.runtime.key(entry) { entry.value.invoke(this) } }
                    overlayContent()
                    menus.Overlay()
                }
            }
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
    Box(modifier.graphicsLayer { clip = false }) {
        Box(Modifier.fillMaxSize().layerBackdrop(track, reuseContent = true), content = sampledContent)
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
    castShadow: Boolean = false,
    role: GlassRole = GlassRole.Header,
    morph: Float = 1f,
    anchor: TransformOrigin = TransformOrigin.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val preferences = LocalZeroGlassSettings.current
    val backdrop = LocalZeroGlassBackdrop.current
    val colors = ZeroTheme.colors
    val hdr = zeroGlassHdrActive()
    val light = colors.surfaceElevated.luminance() > .5f
    val canSample = backdrop != null && LocalView.current.isHardwareAccelerated && preferences.enabled
    val lens = role.zoom > 1f
    val degree = amountOverride ?: preferences.amount
    val optics = zeroGlassOptics(degree, role, lensScale, light)
    val shader = canSample && Build.VERSION.SDK_INT >= 33
    val button = role == GlassRole.Button || role == GlassRole.Header || role == GlassRole.Preview || role == GlassRole.PreviewRegular
    var held by remember { mutableStateOf(false) }
    val impulse = animateFloatAsState(if (held) 1f else 0f,
        if (held) spring(.72f, 600f) else spring(.62f, 360f), label = "Glass press")
    val press = if (!button || !preferences.enabled) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(false, PointerEventPass.Initial)
            held = true
            try {
                do { val event = awaitPointerEvent(PointerEventPass.Final) }
                while (event.changes.any { it.pressed })
            } finally { held = false }
        }
    }.graphicsLayer {
        scaleX = 1f + .04f * impulse.value.coerceIn(0f, 1f)
        scaleY = scaleX
        clip = false
    }
    val glass = when {
        !preferences.enabled -> if (lens) Modifier else Modifier.background(colors.surfaceElevated, shape)
        !canSample -> if (lens) Modifier else Modifier.background(colors.surfaceElevated.copy(alpha =
            if (role.material == GlassMaterial.Regular) .74f else .12f + .17f * optics.degree), shape)
        else -> Modifier.drawPlainBackdrop(
            backdrop = checkNotNull(backdrop), shape = { shape },
            samplingScale = { _, _ -> 1f },
            effects = {
                if (size.minDimension > 0f) {
                    val radius = when (val outline = shape.createOutline(size, layoutDirection, this)) {
                        is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
                        is Outline.Rectangle -> 0f
                        is Outline.Generic -> size.minDimension * .5f
                    }
                    val prefilter = if (optics.diffusion > 0f) {
                        val px = optics.diffusion * density
                        RenderEffect.createBlurEffect(px, px, Shader.TileMode.CLAMP)
                    } else null
                    renderEffect = if (Build.VERSION.SDK_INT >= 33) {
                        val runtime = obtainRuntimeShader("zero_optics", ZERO_GLASS_AGSL).asAndroidRuntimeShader()
                        val lift = maxOf(optics.press, impulse.value.coerceIn(0f, 1f))
                        runtime.bindZeroOptics(size, density, radius, role, optics, light, hdr, lift, morph, anchor)
                        val finish = RenderEffect.createRuntimeShaderEffect(runtime, "content")
                        (if (prefilter == null) finish else RenderEffect.createChainEffect(finish, prefilter)).asComposeRenderEffect()
                    } else prefilter?.asComposeRenderEffect()
                }
            },
            onDrawSurface = { if (!shader && !lens) drawRect(colors.surfaceElevated.copy(alpha = optics.tint)) },
        )
    }
    val highlight = if (hdr) Color(1.15f + .2f * optics.degree, 1.1f + .2f * optics.degree, 1f + .2f * optics.degree,
        .19f + optics.specular * .64f, ColorSpaces.ExtendedSrgb)
        else colors.textPrimary.copy(alpha = .045f + optics.specular * .66f)
    val shadow = if (castShadow && preferences.enabled) Modifier.shadow(
        elevation = 3.dp, shape = shape, clip = false,
        ambientColor = colors.textPrimary.copy(alpha = .12f),
        spotColor = colors.textPrimary.copy(alpha = .19f),
    ) else Modifier
    Box(
        modifier.then(press).then(shadow).graphicsLayer {
            this.shape = shape
            clip = true
        }.then(glass).then(if (!preferences.enabled || shader) Modifier else Modifier.drawWithCache {
            val edge = shape.createOutline(size, layoutDirection, this)
            val brush = Brush.linearGradient(
                listOf(highlight, Color.Transparent, highlight.copy(alpha = highlight.alpha * .45f)).normalizeColorSpace(if (hdr) ColorSpaces.ExtendedSrgb else ColorSpaces.Srgb),
                start = Offset.Zero,
                end = Offset(size.width * .8f, size.height),
            )
            val stroke = Stroke((.25f + optics.specular * if (lens) 1.12f else .7f).dp.toPx())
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

@RequiresApi(33)
internal fun android.graphics.RuntimeShader.bindZeroOptics(
    extent: Size, density: Float, radius: Float, role: GlassRole, optics: ZeroGlassOptics,
    light: Boolean, hdr: Boolean, lift: Float = optics.press, morph: Float = 1f,
    anchor: TransformOrigin = TransformOrigin.Center,
) {
    setFloatUniform("extent", extent.width, extent.height)
    setFloatUniform("cornerRadius", radius.coerceIn(0f, extent.minDimension * .5f))
    setFloatUniform("bevelWidth", minOf(optics.refractionHeight * density, extent.minDimension * .42f))
    setFloatUniform("thickness", optics.refractionAmount * density)
    setFloatUniform("degree", optics.degree)
    setFloatUniform("ior", optics.index)
    setFloatUniform("dispersion", optics.dispersion)
    setFloatUniform("specular", optics.specular)
    setFloatUniform("tint", optics.tint)
    setFloatUniform("magnification", optics.magnification)
    setFloatUniform("press", lift)
    setFloatUniform("clearLens", if (role.zoom > 1f) 1f else 0f)
    setFloatUniform("thumb", if (role == GlassRole.Thumb) 1f else 0f)
    setFloatUniform("regular", if (role.material == GlassMaterial.Regular) 1f else 0f)
    setFloatUniform("lightSurface", if (light) 1f else 0f)
    setFloatUniform("headroom", if (hdr) 1.15f + .2f * optics.degree else 1f)
    setFloatUniform("phase", when (role) {
        GlassRole.Menu -> morph.coerceIn(0f, 1f)
        GlassRole.DockLens -> lift
        else -> 1f
    })
    setFloatUniform("anchor", anchor.pivotFractionX, anchor.pivotFractionY)
}

// All distances are native consumer pixels. Only the blurred child is visible to Regular.
internal const val ZERO_GLASS_AGSL = """
uniform shader content;
uniform float2 extent, anchor;
uniform float cornerRadius, bevelWidth, thickness, degree, ior, dispersion;
uniform float specular, tint, magnification, press, clearLens, thumb, regular, lightSurface, headroom, phase;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    float2 v = max(q, float2(0.0));
    // A superellipse has zero curvature at the join with the straight section.
    // Preserve circular controls and approach the capsule continuously.
    float power = 2.0 + 0.48 * (1.0 - smoothstep(0.72, 1.0, r / max(min(b.x,b.y),0.01)));
    float2 u = v / max(r, 1.0);
    float curve = pow(pow(u.x,power) + pow(u.y,power), 1.0/power) * max(r,1.0);
    return curve + min(max(q.x, q.y), 0.0) - r;
}
float smin(float a, float b, float k) {
    float h = max(k - abs(a-b), 0.0) / max(k, 0.0001);
    return min(a,b) - h*h*k*0.25;
}
float field(float2 p) {
    float2 b = extent * 0.5;
    float d = sdRoundedBox(p,b,cornerRadius);
    if (phase >= 0.999) return d;
    float span = min(b.x,b.y);
    float neck = 4.0 * phase * (1.0-phase);
    float r = span * mix(0.83,0.44,phase);
    float2 seed = (anchor*2.0-1.0) * (b-r);
    float inset = span * neck * mix(0.19,0.10,clearLens);
    float panel = sdRoundedBox(p,b-inset,max(0.0,cornerRadius-inset));
    float bulb = length(p-seed) - r;
    return max(d,smin(panel,bulb,0.36*span*neck));
}
float2 surfaceNormal(float2 p) {
    float2 e = float2(1.0,0.0);
    float2 g = float2(field(p+e.xy)-field(p-e.xy), field(p+e.yx)-field(p-e.yx));
    return g / max(length(g), 0.0001);
}
half4 fetchColor(float2 p) {
    return content.eval(clamp(p,float2(0.5),extent-0.5));
}
half4 opticalSample(float2 p) {
    if (clearLens < 0.5) return fetchColor(p);
    float2 a = float2(0.375,0.125), b = float2(-0.125,0.375);
    return (fetchColor(p+a)+fetchColor(p-a)+fetchColor(p+b)+fetchColor(p-b)) * 0.25;
}
float3 straight(half4 c) { return float3(c.rgb) / max(float(c.a),0.0001); }
float ign(float2 p) { return fract(52.9829189 * fract(dot(p,float2(0.06711056,0.00583715)))); }

half4 main(float2 xy) {
    float2 p = xy - extent*0.5;
    float d = field(p);
    if (d >= 0.5) return half4(0.0);
    float mask = 1.0 - smoothstep(-0.5,0.5,d);
    float t = clamp(-d / max(bevelWidth,0.001),0.0,1.0);
    float h = sqrt(max(0.0,1.0-(1.0-t)*(1.0-t)));
    float2 n = surfaceNormal(p);
    float slope = (1.0-t) / max(h,0.015);
    float strength = (0.35 + 0.65*degree) * (1.0+0.20*press);
    float3 N = normalize(float3(n*slope*strength, 1.0));
    float2 shift = refract(float3(0.0,0.0,-1.0),N,1.0/ior).xy * thickness;
    float delta = dispersion * dot(N.xy,N.xy);
    float2 q = xy - p * (1.0-1.0/magnification) * smoothstep(0.0,1.0,t);
    half4 green = opticalSample(q+shift);
    if (green.a <= 0.0001) return half4(0.0);
    float3 c = straight(green);
    if (delta > 0.0001) {
        c.r = straight(opticalSample(q+shift*(1.0-delta))).r;
        c.b = straight(opticalSample(q+shift*(1.0+delta))).b;
    }
    float3 rgb = toLinearSrgb(c);
    float3 luma = float3(0.2126,0.7152,0.0722);
    float Y = max(0.0,dot(rgb,luma));
    // The Gaussian child is already low-frequency. Preserve original glyph colors on tracks.
    rgb = mix(float3(Y),rgb,1.0+0.22*degree*(1.0-clearLens));
    float3 sigma = mix(float3(1.0,0.86,0.70),float3(0.72,0.56,0.38),lightSurface);
    float3 transmission = exp(-sigma * tint * (0.6+0.4*h));
    rgb = rgb*transmission + lightSurface*(1.0-transmission);
    float protection = 1.0-clearLens;
    float ceiling = mix(0.137,0.124,regular);
    float floorY = mix(0.285,0.31,regular);
    float3 darkInkBg = mix(rgb,float3(1.0),clamp((floorY-Y)/max(1.0-Y,0.001),0.0,1.0));
    float3 paleInkBg = rgb * min(1.0,ceiling/max(Y,0.001));
    rgb = mix(rgb,mix(paleInkBg,darkInkBg,lightSurface),protection);
    float facing = 1.0-max(N.z,0.0);
    float fresnel = 0.04 + 0.96*pow(facing,5.0);
    float3 keyLight = normalize(float3(-0.55,-0.80,0.25));
    float3 fillLight = normalize(float3(0.45,0.85,0.28));
    float key = pow(max(dot(N,keyLight),0.0),24.0) * (1.0-smoothstep(0.3,1.5,-d));
    float fill = pow(max(dot(N,fillLight),0.0),8.0) * (1.0-smoothstep(0.6,3.6,-d));
    float bright = smoothstep(0.55,0.96,Y);
    // Small controls have only a few physical pixels for reflection. Broaden the arcs
    // on the curved caps without washing out the middle of the slider track.
    float polar = dot(n,normalize(float2(-0.55,-0.80)));
    float arc = (pow(max(polar,0.0),3.0)+0.45*pow(max(-polar,0.0),2.0));
    float edge = exp(-abs(d+1.05)*1.35) * (1.0-smoothstep(0.8,1.0,t));
    float gain = specular * (1.0-0.32*bright) * (0.85+0.65*fresnel);
    rgb *= 1.0 - 0.095*bright*(1.0-t)*degree;
    rgb += (0.14 + 0.86*degree) * (0.10 + 0.48*thumb + 0.13*clearLens) * edge * arc;
    rgb += gain*(key*float3(0.96,1.0,1.08)+0.45*fill*float3(1.0,0.91,0.80))*headroom*headroom;
    float caustic = (1.0-smoothstep(0.8,1.0,t)) * exp(-72.0*(t-0.36)*(t-0.36)) * pow(abs(dot(n,keyLight.xy)),3.0);
    rgb += gain*(0.09+0.22*degree)*caustic*float3(0.8,0.91,1.0);
    float noise = (ign(xy)-ign(xy.yx+float2(19.0,71.0))) * (0.5/255.0);
    float3 result = clamp(fromLinearSrgb(max(rgb,float3(0.0))) + noise,0.0,headroom);
    float alpha = float(green.a) * mask;
    return half4(result*alpha,alpha);
}
"""
