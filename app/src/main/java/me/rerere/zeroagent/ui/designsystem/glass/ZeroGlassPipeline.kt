package me.rerere.zeroagent.ui.designsystem.glass

import android.os.Build
import androidx.annotation.RequiresApi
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberBackdrop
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.NativeControlLensStyle
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.nativeControlGlass
import io.github.neoruaa.glasmio.glass.nativeControlLens
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.BackdropEffectScope
import io.github.neoruaa.glasmio.glass.render.drawBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.blur
import io.github.neoruaa.glasmio.glass.render.highlight.Highlight
import io.github.neoruaa.glasmio.glass.render.highlight.HighlightStyle
import io.github.neoruaa.glasmio.glass.render.shadow.Shadow
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.vendor.glasmioLens
import me.rerere.zeroagent.ui.designsystem.glass.vendor.kyantVibrancy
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
    SwitchThumb(GlassMaterial.Clear, 0f, 0f, 4f, 1.12f),
    Composer(GlassMaterial.Regular, 14f, 17f, 10f),
    Header(GlassMaterial.Regular, 12f, 14f, 8f),
    Menu(GlassMaterial.Regular, 14f, 16f, 10f),
    // Never erase the pattern before the Clear lens bends it. Regular retains the text filter.
    Preview(GlassMaterial.Clear, 4f, 4.5f, 10f),
    PreviewRegular(GlassMaterial.Regular, 4f, 14f, 10f),
}

internal data class ZeroGlassOptics(
    val degree: Float, val refractionAmount: Float, val refractionHeight: Float,
    val dispersion: Float, val specular: Float, val diffusion: Float, val tint: Float,
    val magnification: Float, val press: Float,
) {
    fun inPixels(density: Float, extent: Size): ZeroGlassPixelOptics = ZeroGlassPixelOptics(
        blurRadius = diffusion * density,
        refractionHeight = minOf(refractionHeight * density, extent.minDimension * .48f),
        refractionAmount = refractionAmount * density,
    )
}

internal data class ZeroGlassPixelOptics(val blurRadius: Float, val refractionHeight: Float, val refractionAmount: Float)

@RequiresApi(33)
internal fun BackdropEffectScope.applyZeroGlassLens(
    pixels: ZeroGlassPixelOptics,
    optics: ZeroGlassOptics,
    displacement: Float = pixels.refractionAmount,
    press: Float = 0f,
    morph: Float = 1f,
    anchor: TransformOrigin = TransformOrigin.Center,
) {
    // Reserve support before Glasmio binds the padded capture origin.
    // Use the same whole-pixel guard on both sides. Asymmetric atlas rounding
    // shifts high-slope rays when the capture is replayed at its native size.
    padding = kotlin.math.ceil(maxOf(padding, pixels.blurRadius * 2f + displacement))
    blur(pixels.blurRadius)
    kyantVibrancy(saturation = 1f + .18f * optics.degree)
    glasmioLens(
        refractionHeight = pixels.refractionHeight,
        refractionAmount = displacement,
        depthEffect = true,
        chromaticAberration = optics.dispersion,
        outerRefractionHeight = pixels.refractionHeight * .52f,
        outerRefractionAmount = displacement * .25f,
        refractionOpacity = optics.degree * .34f,
        press = press,
        morph = morph,
        anchor = anchor,
    )
}

internal fun zeroGlassOptics(value: Float, role: GlassRole = GlassRole.Preview, lift: Float = 0f,
                             lightSurface: Boolean = false): ZeroGlassOptics {
    val d = if (value.isFinite()) value.coerceIn(0f, 1f) else 1f
    val pressure = if (lift.isFinite()) lift.coerceIn(0f, 1f) else 0f
    val lens = role.zoom > 1f
    val absorption = when {
        lens -> 0f
        lightSurface -> .055f
        role.material == GlassMaterial.Regular -> .052f
        else -> .034f
    }
    return ZeroGlassOptics(
        degree = d, refractionAmount = .12f + (if (lens) 10f else 22f) * d,
        refractionHeight = role.bevel * (.30f + .70f * d), dispersion = .12f * d,
        specular = .025f + .22f * d, diffusion = role.minBlur + (role.maxBlur - role.minBlur) * d,
        tint = absorption * (1f - .42f * d), magnification = 1f + (role.zoom - 1f) * pressure,
        press = pressure,
    )
}

internal data class ZeroGlassSettings(
    val enabled: Boolean = true,
    val amount: Float = 1f,
    val hdrEnabled: Boolean = true,
)

internal val LocalZeroGlassSettings = compositionLocalOf { ZeroGlassSettings() }
internal val LocalZeroGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }
private val LocalZeroControlPortal = staticCompositionLocalOf<Backdrop?> { null }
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
    splitPortal: Boolean = false,
    controlFace: LayerBackdrop? = null,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) {
    val page = LocalZeroGlassBackdrop.current
    val track = rememberLayerBackdrop()
    val source = when {
        // Preserve the page only where the raised lens extends beyond the finished capsule.
        includePage && page != null && splitPortal && controlFace != null -> rememberCombinedBackdrop(page, controlFace)
        includePage && page != null && splitPortal -> page
        includePage && page != null -> rememberCombinedBackdrop(page, track)
        else -> track
    }
    val portal = track.takeIf { includePage && page != null && splitPortal }
    Box(modifier.graphicsLayer { clip = false }) {
        Box(Modifier.fillMaxSize().layerBackdrop(track, reuseContent = true), content = sampledContent)
        CompositionLocalProvider(LocalZeroGlassBackdrop provides source, LocalZeroControlPortal provides portal) {
            overlayContent()
        }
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
    morphProgress: (() -> Float)? = null,
    exportedBackdrop: LayerBackdrop? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val preferences = LocalZeroGlassSettings.current
    val backdrop = LocalZeroGlassBackdrop.current
    val portal = LocalZeroControlPortal.current
    val colors = ZeroTheme.colors
    val light = colors.surfaceElevated.luminance() > .5f
    val hardware = LocalView.current.isHardwareAccelerated
    val canSample = backdrop != null && hardware && preferences.enabled && Build.VERSION.SDK_INT >= 31
    val nativeEffect = canSample && Build.VERSION.SDK_INT >= 33
    val isLens = role.zoom > 1f
    val optics = zeroGlassOptics(amountOverride ?: preferences.amount, role, lensScale, light)
    // The callback runs inside Glasmio's padded capture with drawContext.size
    // already set to the consumer extent. Scale about that exact optical center.
    val zoom = optics.magnification
    val lensBackdrop = if (backdrop != null && nativeEffect && isLens && zoom != 1f) {
        rememberBackdrop(backdrop) { drawSource -> scale(zoom, zoom, pivot = center) { drawSource() } }
    } else backdrop
    val lensPortal = if (portal != null && nativeEffect && role == GlassRole.DockLens && zoom != 1f) {
        rememberBackdrop(portal) { drawSource -> scale(zoom, zoom, pivot = center) { drawSource() } }
    } else portal
    val button = role == GlassRole.Button || role == GlassRole.Header ||
        role == GlassRole.Preview || role == GlassRole.PreviewRegular
    var held by remember { mutableStateOf(false) }
    val impulse = animateFloatAsState(
        if (held) 1f else 0f,
        if (held) spring(.72f, 600f) else spring(.62f, 360f),
        label = "Glass press",
    )
    val press = if (!button || !preferences.enabled) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(false, PointerEventPass.Initial)
            held = true
            try {
                do { val event = awaitPointerEvent(PointerEventPass.Final) }
                while (event.changes.any { it.pressed })
            } finally { held = false }
        }
    }
    val glass = when {
        !preferences.enabled -> if (isLens) Modifier else Modifier.background(colors.surfaceElevated, shape)
        !canSample -> Modifier.background(
            if (isLens) colors.textPrimary.copy(alpha = .34f)
            else colors.surfaceElevated.copy(alpha = if (role.material == GlassMaterial.Regular) .16f else .08f),
            shape,
        )
        else -> Modifier.drawBackdrop(
            backdrop = checkNotNull(lensBackdrop),
            exportedBackdrop = exportedBackdrop,
            shape = { shape },
            samplingScale = { _, _ -> 1f },
            layerBlock = if (button) ({
                scaleX = 1f + .04f * impulse.value.coerceIn(0f, 1f)
                scaleY = scaleX
                clip = false
            }) else null,
            highlight = if (nativeEffect && !isLens) ({
                Highlight(
                    width = .85.dp,
                    blurRadius = .38.dp,
                    alpha = optics.specular * when (role) {
                        GlassRole.Preview, GlassRole.PreviewRegular -> 2.8f
                        GlassRole.Dock -> 2.1f
                        else -> 1.35f
                    },
                    style = HighlightStyle.Default(
                        color = Color(0xfff3f8ff), angle = -34f, falloff = 1.15f,
                        clear = role.material == GlassMaterial.Clear,
                    ),
                )
            }) else null,
            shadow = if (castShadow && !isLens) ({ Shadow.Default }) else null,
            effects = {
                val pixels = optics.inPixels(density, size)
                val lift = maxOf(optics.press, impulse.value.coerceIn(0f, 1f))
                val phase = if (role == GlassRole.Menu) {
                    (morphProgress?.invoke() ?: morph).coerceIn(0f, 1f)
                } else 1f
                if (nativeEffect && isLens) {
                    nativeControlLens(
                        style = when (role) {
                            GlassRole.DockLens -> NativeControlLensStyle.TabBarIndicator
                            GlassRole.SwitchThumb -> NativeControlLensStyle.SwitchThumb
                            else -> NativeControlLensStyle.SliderThumb
                        },
                        liftProgress = optics.press,
                        isDark = !light,
                        liftedContent = lensPortal.takeIf { role == GlassRole.DockLens },
                        restingColor = if (role == GlassRole.DockLens) Color.Unspecified else colors.textPrimary,
                    )
                } else if (nativeEffect) {
                    val clear = role.material == GlassMaterial.Clear
                    val material = if (clear) NavigationGlassMaterial.Clear else NavigationGlassMaterial.RegularSmall
                    nativeControlGlass(
                        isDark = !light,
                        materialAlpha = if (clear) .22f else .34f,
                        material = material,
                        overlayColor = colors.surfaceElevated.copy(alpha = optics.tint),
                    ) {
                        // Reserve the preblur and signed rays before Glasmio binds the capture origin.
                        // Distances and density are on the full-resolution grid.
                        val displacement = pixels.refractionAmount * (1f + .2f * lift) * (.7f + .3f * phase)
                        applyZeroGlassLens(pixels, optics, displacement, press = lift, morph = phase, anchor = anchor)
                    }
                } else {
                    blur(pixels.blurRadius)
                }
            },
            onDrawSurface = {
                if (!nativeEffect) {
                    val tint = if (isLens) colors.textPrimary.copy(alpha = .34f)
                        else colors.surfaceElevated.copy(alpha = optics.tint)
                    drawRect(tint)
                }
            },
        )
    }
    Box(modifier.then(press).then(glass), contentAlignment = contentAlignment, content = content)
}
