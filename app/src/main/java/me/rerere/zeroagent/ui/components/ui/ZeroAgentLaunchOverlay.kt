package me.rerere.zeroagent.ui.components.ui

import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassHdrActive
import androidx.compose.ui.graphics.drawscope.Stroke
import me.rerere.zeroagent.ui.designsystem.ZeroAccentBlue
import me.rerere.zeroagent.ui.designsystem.ZeroAccentMint
import me.rerere.zeroagent.ui.designsystem.ZeroAccentLavender
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import me.rerere.zeroagent.R

/** Show once per cold launch, above the ready app; removal is owned by the caller. */
@Composable
fun ZeroAgentLaunchOverlay(ready: Boolean = true, onFinished: () -> Unit) {
    val hdr = zeroGlassHdrActive()
    val colorSpace = if (hdr) ColorSpaces.ExtendedSrgb else ColorSpaces.Srgb
    val progress = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val finish = rememberUpdatedState(onFinished)
    val motion = remember { ValueAnimator.areAnimatorsEnabled() }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(if (motion) 700 else 250, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        androidx.compose.runtime.snapshotFlow { progress.value }.first { it >= 1f }
        fade.animateTo(0f, tween(if (motion) 160 else 0))
        finish.value()
    }
    Surface(Modifier.fillMaxSize().graphicsLayer {
        alpha = fade.value
    }, color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = 1f
                scaleX = .94f + .06f * progress.value
                scaleY = scaleX
                translationY = (1f - progress.value) * 12.dp.toPx()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            if (motion) Box(Modifier.size(132.dp).drawWithCache {
                val shades = listOf(ZeroAccentBlue, ZeroAccentMint, ZeroAccentLavender)
                val glint = if (hdr) Color(.87f, .71f, 1.34f, 1f, ColorSpaces.ExtendedSrgb) else ZeroAccentLavender
                val gradient = Brush.sweepGradient((shades + glint + ZeroAccentBlue).normalizeColorSpace(colorSpace))
                val halo = Brush.radialGradient(listOf(ZeroAccentBlue.copy(alpha = .3f), Color.Transparent).normalizeColorSpace(colorSpace))
                val stroke = Stroke(3.dp.toPx())
                onDrawBehind {
                    val t = progress.value
                    drawCircle(halo, radius = size.minDimension * .49f, alpha = .45f + .55f * t)
                    val spread = 1f - ((t / .62f).coerceIn(0f, 1f))
                    val radius = size.minDimension * spread * .36f
                    shades.forEachIndexed { index, tint ->
                        val a = (index * 2.0944f + t * 5f)
                        drawCircle(tint, 6.dp.toPx(), center + Offset(kotlin.math.cos(a) * radius, kotlin.math.sin(a) * radius), alpha = spread)
                    }
                    val bloom = ((t - .28f) / .55f).coerceIn(0f, 1f)
                    if (bloom > 0f) drawCircle(gradient, (18f + 40f * bloom).dp.toPx(), alpha = bloom, style = stroke)
                }
            })
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        }
    }
}
