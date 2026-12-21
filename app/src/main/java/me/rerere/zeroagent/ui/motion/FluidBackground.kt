package me.rerere.zeroagent.ui.motion

import me.rerere.zeroagent.ui.display.hdrHighlightOutput

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawWithCache

import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.ShaderBrush
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import me.rerere.zeroagent.ui.components.ui.rememberMotionEnabled
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import kotlin.math.cos
import kotlin.math.sin

/** 流體空間扭曲；時鐘僅在 draw 讀取，系統移除動畫／離開前景時停止。 */
@Composable
fun FluidBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val time = remember { mutableFloatStateOf(0f) }
    val motion = rememberMotionEnabled()
    LaunchedEffect(motion) {
        if (!motion) return@LaunchedEffect
        var previous = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            time.floatValue += ((now - previous) / 1_000_000_000f).coerceIn(0f, .1f)
            previous = now
            delay(MotionTokens.BackgroundFrameMillis)
        }
    }
    // Surface tones keep the moving background quiet behind chat controls.
    val colors = ZeroTheme.colors
    val palette = remember(colors.background) {
        if (colors.background.luminance() < .45f) listOf(colors.background, Color(0xFF216DA0), Color(0xFF5A4A99), Color(0xFF127568))
        else listOf(colors.background, Color(0xFF84BCFE), Color(0xFFB4A1F5), Color(0xFF75D9C9))
    }
    Box(modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= 33) ShaderFluid(time, palette)
        else CanvasFluid(time, palette)
        content()
    }
}

@RequiresApi(33)
@Composable
private fun ShaderFluid(time: State<Float>, palette: List<Color>) {
    val shader = remember { runCatching { RuntimeShader(FLUID_SHADER) }.getOrNull() }
    if (shader == null) { CanvasFluid(time, palette); return }
    val brush = remember(shader) { ShaderBrush(shader) }
    Box(Modifier.fillMaxSize().hdrHighlightOutput().drawWithCache {
        shader.setFloatUniform("resolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
        palette.forEachIndexed { index, c -> shader.setColorUniform("c$index", c.toArgb()) }
        onDrawBehind {
            shader.setFloatUniform("time", time.value)
            drawRect(brush)
        }
    })
}

@Composable
private fun CanvasFluid(time: State<Float>, palette: List<Color>) {
    Canvas(Modifier.fillMaxSize()) {
        val t = time.value * .20f
        drawRect(palette[0])
        repeat(4) { index ->
            val p = t + index * 1.8f
            val center = Offset(size.width * (.5f + .48f * sin(p)),
                size.height * (.5f + .42f * cos(p * .71f)))
            val radius = size.maxDimension * (.60f + .10f * sin(p * .6f))
            drawCircle(Brush.radialGradient(listOf(palette[1 + index % 3].copy(alpha = .32f),
                Color.Transparent).normalizeColorSpace(), center, radius), radius, center)
        }
    }
}

// AGSL 採連續座標變形與柔和波帶，不是只循環換色。保留底色維持文字對比。
private const val FLUID_SHADER = """
uniform float2 resolution;
uniform float time;
layout(color) uniform half4 c0;
layout(color) uniform half4 c1;
layout(color) uniform half4 c2;
layout(color) uniform half4 c3;
half4 main(float2 coord) {
    float2 uv = coord / resolution;
    float t = time * 0.22;
    float2 p = uv;
    p.x += 0.18 * sin(uv.y * 5.0 + t) + 0.09 * cos(uv.y * 9.0 - t * 0.7);
    p.y += 0.16 * cos(uv.x * 4.0 - t * 0.8);
    float da = p.x - 0.27 - 0.22 * sin(p.y * 3.0 + t);
    float db = p.x - 0.78 - 0.20 * cos(p.y * 4.0 - t);
    float dc = p.y - 0.6 - 0.24 * sin(p.x * 4.0 - t * 0.8);
    float a = exp(-9.0 * da * da);
    float b = exp(-10.0 * db * db);
    float c = exp(-12.0 * dc * dc);
    float3 rgb = mix(c0.rgb, c1.rgb, a * 0.30);
    rgb = mix(rgb, c2.rgb, b * 0.27);
    rgb = mix(rgb, c3.rgb, c * 0.22);
    return half4(rgb, 1.0);
}
"""
