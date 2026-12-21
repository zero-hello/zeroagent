package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.blur
import me.rerere.zeroagent.ui.designsystem.ZeroTheme

internal val ModalDim = Color(0x9914161B)

/** The feather is drawn behind the controls, never into the sampled list. */
@Composable
internal fun Modifier.frostedTopEdge(): Modifier {
    val source = LocalZeroGlassBackdrop.current
    val paper = MaterialTheme.colorScheme.background
    val wash = remember(paper) {
        Brush.verticalGradient(0f to paper.copy(alpha = .96f), .58f to paper.copy(alpha = .90f),
            .83f to paper.copy(alpha = .76f), 1f to paper.copy(alpha = 0f))
    }
    val blur = if (source != null && LocalView.current.isHardwareAccelerated &&
        io.github.neoruaa.glasmio.core.supportsLiquidGlassShaders()) {
        Modifier.progressiveBlurBackdrop(source, progress = 1f, maxRadius = 18.dp)
    } else Modifier
    return then(blur).background(wash)
}

/** Modal text has its own diffusion plane. A transparent window must never expose sharp glyphs. */
@Composable
internal fun FrostedDialogPanel(shape: Shape, content: @Composable () -> Unit) {
    val source = LocalZeroGlassBackdrop.current
    val surface = ZeroTheme.colors.surfaceElevated
    val dark = surface.luminance() < .5f
    val canBlur = source != null && LocalView.current.isHardwareAccelerated && LocalZeroGlassSettings.current.enabled
    val diffuse = if (canBlur && source != null) Modifier.drawPlainBackdrop(
        backdrop = source, shape = { shape }, effects = { blur(28.dp.toPx()) },
    ) else Modifier
    Box(Modifier.fillMaxWidth().shadow(14.dp, shape, clip = false).clip(shape)
        .then(diffuse).background(surface.copy(alpha = if (canBlur) .96f else 1f))
        .border(.75.dp, Color.White.copy(alpha = if (dark) .18f else .55f), shape)) {
        content()
    }
}
