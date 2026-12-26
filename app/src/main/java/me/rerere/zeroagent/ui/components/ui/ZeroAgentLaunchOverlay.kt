package me.rerere.zeroagent.ui.components.ui

import ui.feice.mochi.basic.MochiSurface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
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
import me.rerere.zeroagent.ui.mochi.ZeroAgentMark

/** Show once per cold launch, above the ready app; removal is owned by the caller. */
@Composable
fun ZeroAgentLaunchOverlay(ready: Boolean = true, onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val finish = rememberUpdatedState(onFinished)
    val motion = remember { ValueAnimator.areAnimatorsEnabled() }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(if (motion) 320 else 0, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        androidx.compose.runtime.snapshotFlow { progress.value }.first { it >= 1f }
        fade.animateTo(0f, tween(if (motion) 160 else 0))
        finish.value()
    }
    MochiSurface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, shape = androidx.compose.ui.graphics.RectangleShape) {
        Column(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = fade.value
                scaleX = .94f + .06f * progress.value
                scaleY = scaleX
                translationY = (1f - progress.value) * 12.dp.toPx()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            ZeroAgentMark(Modifier.size(104.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        }
    }
}
