package me.rerere.zeroagent.ui.designsystem.glass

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
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.resolveGlassIntensity
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.rememberCrossWindowBackdrop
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
enum class GlassRole { Header, Button, Composer, Menu, Preview, Panel, Sheet, Notice, Dock }

internal data class ZeroGlassSettings(
    val enabled: Boolean = true,
    val amount: Float = DefaultGlassIntensity,
    val hdrEnabled: Boolean = true,
) {
    val resolvedIntensity: Float
        get() = resolveGlassIntensity(amount)
}

internal val LocalZeroGlassSettings = compositionLocalOf { ZeroGlassSettings() }
internal val LocalZeroGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }
internal val InsideGlassSurface = staticCompositionLocalOf { false }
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
    surfaceOwner: Any? = null,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) {
    val menus = remember { ZeroMenuHost() }
    val slots = remember(surfaceOwner) { ForegroundSlots() }
    val inline = remember(surfaceOwner) { ZeroStripHost() }
    val settings = LocalZeroGlassSettings.current
    val appearance = LocalGlassAppearance.current.copy(
        glassIntensity = settings.resolvedIntensity,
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
                        // A list action's local zIndex must never outrank the input/header or a menu.
                        if (slots.entries.isNotEmpty()) Box(Modifier.matchParentSize()) {
                            slots.entries.forEach { entry -> key(entry) { entry.value.invoke(this) } }
                        }
                        Box(Modifier.matchParentSize(), content = overlayContent)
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
    castShadow: Boolean = false,
    role: GlassRole = GlassRole.Header,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val settings = LocalZeroGlassSettings.current
    val page = LocalZeroGlassBackdrop.current
    val action = role == GlassRole.Button || role == GlassRole.Header || role == GlassRole.Preview
    val inline = LocalZeroStripHost.current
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
                    Modifier.fillMaxSize(), shape, contentAlignment,
                    castShadow = castShadow, role = role, enabled = enabled, content = glyphs,
                )
            },
            content = {
                CompositionLocalProvider(InsideGlassSurface provides true) { content() }
            },
        )
        return
    }
    val nested = InsideGlassSurface.current
    val source = if (nested) null else page ?: LocalZeroToastSources.current?.current?.let { rememberCrossWindowBackdrop(it) }
    if (nested || source == null || !settings.enabled || !LocalView.current.isHardwareAccelerated) {
        val background = if (nested) Modifier else Modifier.background(
            ZeroTheme.colors.surfaceElevated.copy(alpha = if (settings.enabled) .93f - .24f * settings.resolvedIntensity else 1f),
            shape,
        )
        Box(modifier.withAction(enabled, onClick, onLongClick).then(background), contentAlignment = contentAlignment, content = content)
        return
    }
    val appearance = LocalGlassAppearance.current
    val intensity = settings.resolvedIntensity
    val optics = io.github.neoruaa.glasmio.core.glassOptics(intensity)
    // The preview uses white captions over its own dark artwork in both app themes.
    val preview = role == GlassRole.Preview
    val palette = LocalGlassColors.current
    val materialColors = if (preview) remember(palette.accent) { defaultGlassColors(true, palette.accent) } else palette
    val veil = if (preview) androidx.compose.ui.graphics.Color(0xFF091831) else ZeroTheme.colors.surface
    val panel = role == GlassRole.Panel || role == GlassRole.Notice || role == GlassRole.Sheet
    GlasmioBackdropProvider(source) {
        CompositionLocalProvider(
            LocalGlassColors provides materialColors,
            LocalGlassAppearance provides appearance.copy(
                glassIntensity = intensity, adaptiveColorScheme = !preview && appearance.adaptiveColorScheme,
            ),
            InsideGlassSurface provides true,
        ) {
            GlassSurface(
                modifier = modifier,
                backdrop = source,
                shape = shape,
                material = NavigationGlassMaterial.Clear,
                preserveBackdropColors = role == GlassRole.Preview,
                frostRadius = if (panel) optics.panelFrost.dp else optics.frost.dp,
                faceVeil = veil.copy(alpha = when {
                    preview -> .32f - .09f * intensity
                    role == GlassRole.Sheet -> .69f - .15f * intensity
                    role == GlassRole.Notice -> .62f - .12f * intensity
                    role == GlassRole.Panel -> optics.panelVeil + .09f
                    role == GlassRole.Dock -> .48f - .22f * intensity
                    role == GlassRole.Header -> .38f - .25f * intensity
                    role == GlassRole.Button -> .24f - .14f * intensity
                    else -> .12f - .07f * intensity
                }),
                enabled = enabled,
                contentAlignment = contentAlignment,
                observeContentPress = action,
                contentHighlight = LocalInlineHighlight.current,
                castExteriorShadow = castShadow,
                nativeNavigationFlex = action,
                onClick = onClick,
                onLongClick = onLongClick,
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
