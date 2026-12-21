package me.rerere.zeroagent.ui.display

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassHdrActive

/** Display transfer only. The Glasmio source, optical field and SDR render graph are unchanged. */
@Composable
internal fun Modifier.hdrHighlightOutput(): Modifier {
    if (Build.VERSION.SDK_INT < 34 || !zeroGlassHdrActive() || !LocalView.current.isHardwareAccelerated) return this
    val ratio = LocalHdrOutput.current.value
    if (ratio <= 1f) return this
    val output = remember(ratio) { highlightTransfer(ratio) } ?: return this
    return graphicsLayer { renderEffect = output }
}

@RequiresApi(34)
private fun highlightTransfer(ratio: Float) = runCatching {
    val transfer = RuntimeShader(HdrOutput)
    transfer.setFloatUniform("peak", ratio)
    RenderEffect.createRuntimeShaderEffect(transfer, "plane").asComposeRenderEffect()
}.getOrNull()

// Remap the existing bright tail in linear light. Transparent pixels stay premultiplied.
private const val HdrOutput = """
uniform shader plane;
uniform float peak;
half4 main(float2 xy) {
    half4 color = plane.eval(xy);
    if (color.a <= 0.0) return color;
    float3 rgb = toLinearSrgb(color.rgb / color.a);
    float y = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    float scale = mix(1.0, peak, smoothstep(0.36, 1.0, y));
    return half4(fromLinearSrgb(rgb * scale) * color.a, color.a);
}
"""
