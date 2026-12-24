package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioAlertSurface
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import me.rerere.zeroagent.ui.designsystem.ZeroTheme

internal val ModalDim = Color(0x9914161B)

@Composable
internal fun Modifier.frostedTopEdge(): Modifier {
    val source = LocalZeroGlassBackdrop.current ?: return this
    return if (LocalView.current.isHardwareAccelerated && io.github.neoruaa.glasmio.core.supportsLiquidGlassShaders())
        progressiveBlurBackdrop(source, progress = 1f) else this
}

/** Only the solid elevated surface enters the modal lens, never text on the previous page. */
@Composable
internal fun FrostedDialogPanel(@Suppress("UNUSED_PARAMETER") shape: Shape, content: @Composable () -> Unit) {
    val face = rememberCanvasBackdrop(ZeroTheme.colors.surfaceElevated)
    ModalControlPlane(face) {
        GlasmioAlertSurface(
            modifier = Modifier.fillMaxWidth(), title = "", titleContent = {},
            backdrop = face, dimAmount = ModalDim.alpha,
        ) { content() }
    }
}
