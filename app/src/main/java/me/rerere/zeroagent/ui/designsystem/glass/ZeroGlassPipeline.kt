package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.ui.draw.clip
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop

import me.rerere.zeroagent.ui.display.hdrHighlightOutput

import me.rerere.zeroagent.ui.display.supportsWaterHdr

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousCapsule
import io.github.neoruaa.glasmio.core.DefaultGlassIntensity
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.normalizeGlassIntensity
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.display.supportsZeroHdr

internal enum class ZeroGlassTier(val number: Int) {
    Unsupported(0), GpuBlur(1), Agsl(2), WideGamut(3), HdrAware(4),
}

internal fun zeroGlassTier(sdk: Int): ZeroGlassTier = when {
    sdk < 31 -> ZeroGlassTier.Unsupported
    sdk < 33 -> ZeroGlassTier.GpuBlur
    sdk < 35 -> ZeroGlassTier.Agsl
    sdk < 36 -> ZeroGlassTier.WideGamut
    else -> ZeroGlassTier.HdrAware
}

/** Control lenses belong to their Glasmio components. These roles only describe floating surfaces. */
enum class GlassRole { Header, Button, Composer, Menu, Preview, Card }

/** Local control plane. Never replay a page or a panel's own labels inside its actions. */
@Composable
internal fun ModalControlPlane(
    face: Backdrop = rememberCanvasBackdrop(ZeroTheme.colors.surfaceElevated),
    content: @Composable () -> Unit,
) {
    GlasmioBackdropProvider(face) {
        CompositionLocalProvider(
            LocalZeroGlassBackdrop provides face, LocalZeroStripHost provides null,
            LocalSlots provides null, InsideGlassSurface provides false,
            LocalZeroMenuHost provides null, content = content,
        )
    }
}

internal data class ZeroGlassSettings(
    val enabled: Boolean = true,
    val amount: Float = DefaultGlassIntensity,
    val hdrEnabled: Boolean = true,
)

internal val LocalZeroGlassSettings = compositionLocalOf { ZeroGlassSettings() }
internal val LocalZeroGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }
internal val InsideGlassSurface = staticCompositionLocalOf { false }
internal val LocalZeroHdrDisplayOverride = staticCompositionLocalOf<Boolean?> { null }

@Composable
internal fun zeroGlassHdrActive(): Boolean {
    val hdrDisplay = LocalZeroHdrDisplayOverride.current ?: LocalView.current.display.supportsWaterHdr()
    return LocalZeroGlassSettings.current.hdrEnabled && supportsZeroHdr(Build.VERSION.SDK_INT, hdrDisplay)
}

/** Fade the top of a scrolling backdrop without recording a second copy of the list. */
@Composable
internal fun Modifier.zeroGlassTopBlur(): Modifier {
    val backdrop = LocalZeroGlassBackdrop.current ?: return this
    if (!io.github.neoruaa.glasmio.core.supportsLiquidGlassShaders() || !LocalView.current.isHardwareAccelerated) return this
    // The narrow status-bar protection is independent of lens strength.
    return progressiveBlurBackdrop(backdrop, progress = 1f, maxRadius = 2.dp)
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

/** The capture and its consumers share the route transform, including predictive back. */
@Composable
fun ZeroGlassHost(
    modifier: Modifier = Modifier,
    sampledContentClipped: Boolean = false,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) {
    val menus = remember { ZeroMenuHost() }
    val slots = remember { ForegroundSlots() }
    val inline = remember { ZeroStripHost() }
    val settings = LocalZeroGlassSettings.current
    val appearance = LocalGlassAppearance.current.copy(
        glassIntensity = normalizeGlassIntensity(io.github.neoruaa.glasmio.core.GlassInspection.intensityOverride.value ?: settings.amount),
        liquidGlassEnabled = settings.enabled && LocalGlassAppearance.current.liquidGlassEnabled,
        reduceTransparency = !settings.enabled,
    )
    CompositionLocalProvider(LocalZeroMenuHost provides menus, LocalGlassAppearance provides appearance) {
        GlasmioBackdropHost(
            sampledContentClipped = sampledContentClipped,
            modifier = modifier.graphicsLayer { clip = false },
            sampledContent = {
                CompositionLocalProvider(
                    LocalZeroGlassBackdrop provides null,
                    LocalSlots provides slots,
                    LocalZeroStripHost provides inline,
                ) { sampledContent() }
            },
            overlayContent = { page ->
                CompositionLocalProvider(
                    LocalZeroGlassBackdrop provides page,
                    LocalSlots provides null,
                    LocalZeroStripHost provides null,
                ) {
                    Box(Modifier.matchParentSize()) {
                        LocalZeroToastSources.current?.Register()
                        inline.Overlay()
                        slots.entries.forEach { entry -> key(entry) { entry.value.invoke(this) } }
                        overlayContent()
                        menus.Overlay()
                    }
                }
            },
        )
    }
}

/** A thin adapter. Glasmio owns the material, its mip pyramid, optical field and press light. */
@Composable
fun ZeroGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = ContinuousCapsule,
    contentAlignment: Alignment = Alignment.Center,
    amountOverride: Float? = null,
    castShadow: Boolean = false,
    role: GlassRole = GlassRole.Header,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val settings = LocalZeroGlassSettings.current
    val page = LocalZeroGlassBackdrop.current
    val action = enabled && role != GlassRole.Menu && (role != GlassRole.Header || onClick != null || LocalInlineHighlight.current != null)
    // Team cards and their glyphs share one lazy item lifetime. Never leave a deferred
    // card plane in the next tab, even during a rapid switch before the first layout.
    val inline = LocalZeroStripHost.current.takeUnless { role == GlassRole.Button || role == GlassRole.Card }
    if (settings.enabled && page == null && inline != null && !InsideGlassSurface.current) {
        // Move only the face and the glyph recording into the foreground, not the touch target.
        inline.Inline(
            modifier = modifier,
            alignment = contentAlignment,
            enabled = enabled,
            observeContentPress = action,
            onClick = onClick,
            onLongClick = onLongClick,
            surface = { glyphs ->
                ZeroGlassSurface(
                    Modifier.fillMaxSize(), shape, contentAlignment, amountOverride,
                    castShadow = castShadow, role = role, enabled = enabled, content = glyphs,
                )
            },
            content = content,
        )
        return
    }
    val nested = InsideGlassSurface.current
    val face = modifier.withAction(enabled, onClick, onLongClick)
        .tetheredFace(role, action && (!nested || role == GlassRole.Button), LocalInlineHighlight.current)
    // A detached inline button has no page coordinates. Bind to the local theme surface.
    val source = page ?: if (!nested && settings.enabled) rememberCanvasBackdrop(ZeroTheme.colors.surface) else null
    if (nested || source == null || !settings.enabled || !LocalView.current.isHardwareAccelerated) {
        val background = if (nested || settings.enabled) Modifier else Modifier.background(ZeroTheme.colors.surfaceElevated, shape)
        Box(face.clip(shape).then(background), contentAlignment = contentAlignment, content = content)
        return
    }
    val appearance = LocalGlassAppearance.current
    val intensity = normalizeGlassIntensity(io.github.neoruaa.glasmio.core.GlassInspection.intensityOverride.value ?: amountOverride ?: settings.amount)
    GlasmioBackdropProvider(source) {
        CompositionLocalProvider(
            LocalGlassAppearance provides appearance.copy(glassIntensity = intensity),
            InsideGlassSurface provides true,
        ) {
            GlassSurface(
                modifier = face.hdrHighlightOutput(),
                backdrop = source,
                shape = shape,
                material = when (role) {
                    GlassRole.Preview -> NavigationGlassMaterial.Clear
                    GlassRole.Menu -> NavigationGlassMaterial.RegularMedium
                    else -> NavigationGlassMaterial.RegularSmall
                },
                frostRadius = when (role) {
                    GlassRole.Menu -> 18.dp
                    GlassRole.Composer -> 12.dp
                    GlassRole.Header, GlassRole.Button -> 8.dp
                    GlassRole.Card -> 6.dp
                    GlassRole.Preview -> null
                },
                navigationSurfaceAlphaMultiplier = when (role) {
                    GlassRole.Card -> .66f
                    GlassRole.Preview -> 1.25f
                    else -> 1f
                },
                enabled = enabled,
                contentAlignment = contentAlignment,
                observeContentPress = false,
                castExteriorShadow = castShadow || role == GlassRole.Menu,
                nativeNavigationFlex = false,
                content = content,
            )
        }
    }
}

internal fun Modifier.withAction(
    enabled: Boolean,
    click: (() -> Unit)?,
    longClick: (() -> Unit)?,
    interactionSource: MutableInteractionSource? = null,
): Modifier = if (click == null) this else combinedClickable(
    enabled = enabled, interactionSource = interactionSource, indication = null,
    onLongClick = longClick, onClick = click,
)
