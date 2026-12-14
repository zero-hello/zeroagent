package me.rerere.zeroagent.ui.designsystem.glass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.findRootCoordinates
import io.github.neoruaa.glasmio.glass.rememberCrossWindowBackdrop
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousCapsule
import io.github.neoruaa.glasmio.glass.nativeControlGlass
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.BackdropEffectScope
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.blur
import io.github.neoruaa.glasmio.glass.render.shadow.Shadow
import me.rerere.zeroagent.ui.designsystem.glass.vendor.clampGlassSource
import me.rerere.zeroagent.ui.designsystem.glass.vendor.glasmioLens
import me.rerere.zeroagent.ui.designsystem.glass.vendor.kyantVibrancy
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.display.supportsZeroHdr

internal enum class ZeroGlassTier(val number: Int) {
    GpuBlur(1), Agsl(2), WideGamut(3), HdrAware(4),
}

internal fun zeroGlassTier(sdk: Int): ZeroGlassTier = when {
    sdk < 33 -> ZeroGlassTier.GpuBlur
    sdk < 35 -> ZeroGlassTier.Agsl
    sdk < 36 -> ZeroGlassTier.WideGamut
    else -> ZeroGlassTier.HdrAware
}

enum class GlassMaterial { Clear, Regular }

/** Frosting goes from clear to diffuse. Magnifiers keep their own glyph plane in focus. */
enum class GlassRole(val material: GlassMaterial, val minBlur: Float, val maxBlur: Float, val bevel: Float, val zoom: Float = 1f) {
    Dock(GlassMaterial.Clear, 0f, 16f, 11f),
    Button(GlassMaterial.Clear, 0f, 12f, 8f),
    DockLens(GlassMaterial.Clear, 0f, 0f, 7f, 1.10f),
    Thumb(GlassMaterial.Clear, 0f, 0f, 4f, 1.12f),
    SwitchThumb(GlassMaterial.Clear, 0f, 0f, 4f, 1.12f),
    Composer(GlassMaterial.Regular, 1.25f, 19f, 10f),
    Header(GlassMaterial.Regular, 1f, 16f, 8f),
    Menu(GlassMaterial.Regular, 1.5f, 18f, 10f),
    Preview(GlassMaterial.Clear, 0f, 16f, 10f),
    PreviewRegular(GlassMaterial.Regular, 1f, 18f, 10f),
}

internal data class ZeroGlassOptics(
    val degree: Float, val refractionAmount: Float, val refractionHeight: Float,
    val dispersion: Float, val specular: Float, val diffusion: Float, val tint: Float,
    val magnification: Float, val press: Float, val readingPolarity: Float,
) {
    fun inPixels(density: Float, extent: Size): ZeroGlassPixelOptics = ZeroGlassPixelOptics(
        blurRadius = diffusion * density,
        refractionHeight = minOf(refractionHeight * density, extent.minDimension * .48f),
        refractionAmount = minOf(refractionAmount * density, extent.minDimension * .42f),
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
    touch: GlassTouchSample = GlassTouchSample.Idle,
    sourceBounds: Rect? = null,
) {
    // Reserve the Gaussian support and the entire ray before binding the capture origin.
    // The source, shape and RenderEffect grid are all at 1:1 physical pixel resolution.
    padding = kotlin.math.ceil(maxOf(padding, 3f * pixels.blurRadius + displacement + 2f))
    if (sourceBounds != null && pixels.blurRadius > 0f) clampGlassSource(sourceBounds)
    blur(pixels.blurRadius)
    kyantVibrancy(saturation = 1f + .075f * optics.degree)
    glasmioLens(
        refractionHeight = pixels.refractionHeight,
        refractionAmount = displacement,
        dispersion = optics.dispersion,
        specular = optics.specular,
        readingPolarity = optics.readingPolarity,
        press = press,
        morph = morph,
        anchor = anchor,
        touch = touch,
    )
}

internal fun zeroGlassOptics(value: Float, role: GlassRole = GlassRole.Preview, lift: Float = 0f,
                             lightSurface: Boolean = false): ZeroGlassOptics {
    val d = if (value.isFinite()) value.coerceIn(0f, 1f) else 1f
    val pressure = if (lift.isFinite()) lift.coerceIn(0f, 1f) else 0f
    val clear = 1f - d
    val lens = role.zoom > 1f
    return ZeroGlassOptics(
        degree = d,
        refractionAmount = if (lens) 3f + 5f * clear else 3.25f + 17.75f * clear,
        refractionHeight = role.bevel * (.62f + .38f * clear),
        dispersion = .016f + .046f * clear,
        specular = (if (lightSurface) .45f else .62f) * (.68f + .32f * clear),
        diffusion = role.minBlur + (role.maxBlur - role.minBlur) * d * (.55f + .45f * d),
        tint = 0f,
        magnification = 1f + (role.zoom - 1f) * pressure,
        press = pressure,
        // Restrict the luminance shoulder to controls that put ink on top of moving text.
        readingPolarity = when (role) {
            GlassRole.Menu, GlassRole.Composer, GlassRole.Header -> if (lightSurface) -1f else 1f
            else -> 0f
        },
    )
}

internal data class ZeroGlassSettings(
    val enabled: Boolean = true,
    val amount: Float = 1f,
    val hdrEnabled: Boolean = true,
)

internal val LocalZeroGlassSettings = compositionLocalOf { ZeroGlassSettings() }
internal val LocalZeroGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }
internal val LocalGlassSourceFrame = staticCompositionLocalOf<State<LayoutCoordinates?>?> { null }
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
    val degree = LocalZeroGlassSettings.current.amount.coerceIn(0f, 1f)
    if (degree == 0f) return this
    return progressiveBlurBackdrop(backdrop, progress = 1f, maxRadius = 20.dp * degree)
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
    val inline = remember { ZeroStripHost() }
    val source = rememberLayerBackdrop()
    val sourceFrame = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val enabled = LocalZeroGlassSettings.current.enabled
    CompositionLocalProvider(LocalZeroMenuHost provides menus) {
        // Glasmio LayerBackdrop uses consumer.transformFrom(source), including fractional
        // parent transforms. Never apply an additional window offset or inverse press scale.
        Box(modifier.graphicsLayer { clip = false }) {
            CompositionLocalProvider(LocalZeroGlassBackdrop provides null, LocalSlots provides slots, LocalZeroStripHost provides inline) {
                val capture = if (enabled) Modifier.onPlaced { sourceFrame.value = it }.layerBackdrop(source, reuseContent = true) else Modifier
                Box(Modifier.fillMaxSize().then(capture), content = sampledContent)
            }
            CompositionLocalProvider(
                LocalZeroGlassBackdrop provides source.takeIf { enabled },
                LocalGlassSourceFrame provides sourceFrame,
                LocalSlots provides null,
                LocalZeroStripHost provides null,
            ) {
                Box(Modifier.matchParentSize()) {
                    inline.Overlay()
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
    val touch = rememberGlassTouch()
    val source = when {
        // Keep the face and live labels separate until both are mapped to the lens grid.
        includePage && page != null && splitPortal && controlFace != null ->
            rememberCombinedBackdrop(page, controlFace, track)
        includePage && page != null -> rememberCombinedBackdrop(page, track)
        else -> track
    }
    Box(modifier.then(touch.observer).graphicsLayer { clip = false }) {
        Box(Modifier.fillMaxSize().layerBackdrop(track, reuseContent = true), content = sampledContent)
        CompositionLocalProvider(LocalZeroGlassBackdrop provides source, LocalGlassControlTouch provides touch) {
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
    val local = LocalZeroGlassBackdrop.current
    val inline = LocalZeroStripHost.current
    val hardware = LocalView.current.isHardwareAccelerated
    if (preferences.enabled && hardware && local == null && inline != null) {
        inline.Inline(modifier, contentAlignment, surface = { glyphs ->
            ZeroGlassSurface(Modifier.fillMaxSize(), shape, contentAlignment, amountOverride, lensScale,
                castShadow, role, morph, anchor, morphProgress, exportedBackdrop, glyphs)
        }, content = content)
        return
    }
    // Popups and independent sheets can have a different Compose owner. Glasmio
    // maps their viewports in screen space to the existing route layer.
    val backdrop = local ?: LocalZeroToastSources.current?.current?.let { rememberCrossWindowBackdrop(it) }
    val colors = ZeroTheme.colors
    val light = colors.surfaceElevated.luminance() > .5f
    val canSample = backdrop != null && hardware && preferences.enabled && Build.VERSION.SDK_INT >= 31
    val nativeEffect = canSample && Build.VERSION.SDK_INT >= 33
    val isLens = role.zoom > 1f
    val optics = zeroGlassOptics(amountOverride ?: preferences.amount, role, lensScale, light)
    // The callback runs inside Glasmio's padded capture with drawContext.size
    // already set to the consumer extent. Scale about that exact optical center.
    val zoom = optics.magnification
    val lensBackdrop = if (backdrop != null && canSample && isLens && zoom != 1f) {
        rememberBackdrop(backdrop) { drawSource -> scale(zoom, zoom, pivot = center) { drawSource() } }
    } else backdrop
    val button = role == GlassRole.Button || role == GlassRole.Header ||
        role == GlassRole.Preview || role == GlassRole.PreviewRegular
    val sourceFrame = LocalGlassSourceFrame.current
    val controlTouch = if (nativeEffect) LocalGlassControlTouch.current else null
    val touch = controlTouch ?: if (nativeEffect && role != GlassRole.Dock) rememberGlassTouch() else null
    var frame by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val observe = when {
        !nativeEffect -> Modifier
        touch == null || controlTouch != null -> Modifier.onPlaced { frame = it }
        else -> touch.observer.onPlaced { frame = it }
    }
    val glass = when {
        !preferences.enabled || !hardware || Build.VERSION.SDK_INT < 31 ->
            if (isLens) Modifier else Modifier.background(colors.surfaceElevated, shape)
        backdrop == null -> Modifier // A window has not registered a source yet. Never paint a fake frame.
        else -> Modifier.drawBackdrop(
            backdrop = checkNotNull(lensBackdrop),
            exportedBackdrop = exportedBackdrop,
            shape = { shape },
            samplingScale = { _, _ -> 1f },
            layerBlock = if (button && touch != null) ({
                scaleX = 1f + .035f * touch.pressure.value.coerceIn(0f, 1f)
                scaleY = scaleX
                clip = false
            }) else null,
            highlight = null,
            shadow = if (castShadow && !isLens) ({ Shadow.Default }) else null,
            effects = {
                val pixels = optics.inPixels(density, size)
                val gesture = touch?.sample(size, frame) ?: GlassTouchSample.Idle
                val phase = (morphProgress?.invoke() ?: morph).coerceIn(0f, 1f)
                val smallThumb = role == GlassRole.Thumb || role == GlassRole.SwitchThumb
                if (Build.VERSION.SDK_INT < 33) {
                    // API 31–32 support RenderEffect/CLAMP, but do not expose RuntimeShader.
                    // With no padded atlas, CLAMP replicates the outermost valid source pixels.
                    blur(pixels.blurRadius)
                } else {
                    // Native completion handles coverage and exported planes. Zero material opacity
                    // leaves the explicit optical plane intact without a second tint, rim or scrim.
                    nativeControlGlass(
                        isDark = !light,
                        materialAlpha = 0f,
                        idleColor = if (smallThumb) colors.textPrimary.copy(alpha = (.64f + .16f * optics.degree) * (1f - optics.press))
                            else Color.Transparent,
                        material = if (role.material == GlassMaterial.Regular) NavigationGlassMaterial.RegularSmall
                            else NavigationGlassMaterial.Clear,
                    ) {
                        val displacement = pixels.refractionAmount * (1f + .14f * gesture.pressure) * (.7f + .3f * phase)
                        val source = sourceFrame?.value
                        val consumer = frame
                        val bounds = if (!isLens && source?.isAttached == true && consumer?.isAttached == true &&
                            source.findRootCoordinates() === consumer.findRootCoordinates()) {
                            consumer.localBoundingBoxOf(source, clipBounds = false)
                        } else null
                        applyZeroGlassLens(pixels, optics, displacement, gesture.pressure, phase, anchor, gesture, bounds)
                    }
                }
            },
        )
    }
    Box(modifier.then(observe).then(glass), contentAlignment = contentAlignment, content = content)
}
