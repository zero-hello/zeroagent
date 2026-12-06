package me.rerere.zeroagent.ui.designsystem.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.drawBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.blur
import io.github.neoruaa.glasmio.glass.render.effects.colorFilter
import io.github.neoruaa.glasmio.glass.render.effects.lens
import io.github.neoruaa.glasmio.glass.render.effects.vibrancy
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.display.supportsZeroHdr
import kotlin.math.roundToInt

internal enum class ZeroGlassTier(val number: Int) {
    GpuBlur(1), Agsl(2), WideGamut(3), HdrAware(4),
}

internal fun zeroGlassTier(sdk: Int, shadersAvailable: Boolean = true): ZeroGlassTier = when {
    sdk < 33 || !shadersAvailable -> ZeroGlassTier.GpuBlur
    sdk < 35 -> ZeroGlassTier.Agsl
    sdk < 36 -> ZeroGlassTier.WideGamut
    else -> ZeroGlassTier.HdrAware
}

internal val ZeroGlassStops = listOf(0f, 1f / 3f, 2f / 3f, 1f)
internal fun zeroGlassStop(value: Float): Int =
    if (value.isFinite()) (value.coerceIn(0f, 1f) * ZeroGlassStops.lastIndex).roundToInt() else 1

@Immutable
internal data class ZeroGlassSettings(
    val enabled: Boolean = true,
    val amount: Float = 1f / 3f,
    val hdrEnabled: Boolean = true,
)

internal val LocalZeroGlassSettings = staticCompositionLocalOf { ZeroGlassSettings() }
internal val LocalZeroGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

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
    shape: Shape = CircleShape,
    contentAlignment: Alignment = Alignment.Center,
    amountOverride: Float? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val preferences = LocalZeroGlassSettings.current
    val backdrop = LocalZeroGlassBackdrop.current
    val colors = ZeroTheme.colors
    val view = LocalView.current
    val hdr = preferences.hdrEnabled && supportsZeroHdr(Build.VERSION.SDK_INT, view.display?.isHdr == true)
    val amount = (amountOverride ?: preferences.amount).let { if (it.isFinite()) it.coerceIn(0f, 1f) else 1f / 3f }
    val sdk = Build.VERSION.SDK_INT
    val areShadersEligible = zeroGlassTier(sdk) != ZeroGlassTier.GpuBlur
    val tint = colors.surfaceElevated.copy(alpha = .24f + .69f * amount)
    val gpuColorMatrix = remember { ColorMatrixColorFilter(ColorMatrix().apply { setToSaturation(1.12f) }) }
    val glass = when {
        !preferences.enabled -> Modifier.background(colors.surfaceElevated, shape)
        backdrop == null || !view.isHardwareAccelerated -> Modifier.background(colors.surfaceElevated, shape)
        else -> Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                blur((2f + amount * 14f).dp.toPx())
                val blurred = renderEffect
                val applied = areShadersEligible && runCatching {
                    padding = maxOf(padding, 16.dp.toPx())
                    vibrancy(1.15f)
                    lens(
                        refractionHeight = 14.dp.toPx(),
                        refractionAmount = (15f - 8f * amount).dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = true,
                    )
                }.isSuccess
                if (!applied) {
                    renderEffect = blurred
                    colorFilter(gpuColorMatrix)
                }
            },
            onDrawSurface = { drawRect(tint) },
        )
    }
    val highlight = if (hdr) Color(1.42f, 1.34f, 1.25f, .47f, ColorSpaces.ExtendedSrgb)
        else colors.textPrimary.copy(alpha = .20f)
    Box(
        modifier.then(glass).clip(shape).then(if (!preferences.enabled) Modifier else Modifier.drawWithCache {
            val edge = shape.createOutline(size, layoutDirection, this)
            val brush = Brush.linearGradient(
                listOf(highlight, colors.borderSubtle, Color.Transparent),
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
