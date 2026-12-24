package me.rerere.zeroagent.ui.designsystem.glass

import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop

import me.rerere.zeroagent.ui.display.hdrHighlightOutput

import me.rerere.zeroagent.ui.display.supportsWaterHdr

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import com.kyant.capsule.ContinuousCapsule
import io.github.neoruaa.glasmio.core.DefaultGlassDiffusion
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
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
            LocalZeroGlassBackdrop provides face,
            LocalSlots provides null, InsideGlassSurface provides false,
            LocalZeroMenuHost provides null, content = content,
        )
    }
}

internal data class ZeroGlassSettings(
    val enabled: Boolean = true,
    val amount: Float = DefaultGlassDiffusion,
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
    val settings = LocalZeroGlassSettings.current
    val appearance = LocalGlassAppearance.current.copy(
        glassDiffusion = effectiveDiffusion(settings.amount),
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
                ) { sampledContent() }
            },
            overlayContent = { page ->
                CompositionLocalProvider(
                    LocalZeroGlassBackdrop provides page,
                    LocalSlots provides null,
                ) {
                    Box(Modifier.matchParentSize()) {
                        LocalZeroToastSources.current?.Register()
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
    role: GlassRole = GlassRole.Header,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val settings = LocalZeroGlassSettings.current
    val nested = InsideGlassSurface.current
    val source = controlBackdrop()
    if (nested || !settings.enabled || !LocalView.current.isHardwareAccelerated) {
        val base = if (nested) modifier else modifier.background(ZeroTheme.colors.surfaceElevated, shape)
        val target = if (onClick == null) base else base.combinedClickable(
            enabled = enabled, onClick = onClick, onLongClick = onLongClick,
        )
        Box(target, contentAlignment = contentAlignment, content = content)
        return
    }
    val base = LocalGlassAppearance.current
    val appearance = if (amountOverride == null) base else base.copy(glassDiffusion = effectiveDiffusion(amountOverride))
    GlasmioBackdropProvider(source) {
        CompositionLocalProvider(LocalGlassAppearance provides appearance, InsideGlassSurface provides true) {
            if (role == GlassRole.Card && onLongClick == null) {
                io.github.neoruaa.glasmio.ui.GlasmioCard(modifier, source, onClick.takeIf { enabled }, content)
            } else {
                GlassSurface(
                    modifier = modifier.hdrHighlightOutput(), backdrop = source, shape = shape,
                    enabled = enabled, contentAlignment = contentAlignment,
                    onClick = onClick, onLongClick = onLongClick, content = content,
                )
            }
        }
    }
}

/** A control in sampled content may only sample its own painted container, never its ancestor. */
@Composable
internal fun controlBackdrop(): Backdrop = LocalZeroGlassBackdrop.current
    ?: rememberCanvasBackdrop(ZeroTheme.colors.surface)
