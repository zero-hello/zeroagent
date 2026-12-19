package me.rerere.zeroagent.ui.pages.setting

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import me.rerere.zeroagent.BuildConfig
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroAgentMark
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassHost
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic
import kotlin.math.*
import kotlin.random.Random

@Composable
internal fun BurstLaunchMark(launchBurst: () -> Unit) {
    val window = remember { BurstTapWindow() }
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    ZeroAgentMark(Modifier.size(96.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .clickable(interactionSource = null, indication = null) {
            val count = window.tap(android.os.SystemClock.elapsedRealtime())
            view.zeroHaptic(when (count) { 6 -> ZeroHaptic.Success; in 4..5 -> ZeroHaptic.SoftImpact; else -> ZeroHaptic.SelectionTick })
            scope.launch {
                scale.snapTo(.94f - .009f * count)
                scale.animateTo(1f, spring(.54f, 480f))
            }
            if (count == 6) launchBurst()
        }, stringResource(R.string.accessibility_app_logo))
}

private val Ice = Color(0xFFDBE9FE)
private val Signal = Color(0xFF8BD8FF)

private const val WaveProgram = """
uniform shader image;
uniform float2 origin;
uniform float radius;
uniform float strength;
half4 main(float2 p) {
    float2 v = p - origin;
    float r = max(length(v), 0.01);
    float d = (r - radius) / max(origin.x * 0.085, 1.0);
    float band = exp(-d*d);
    float bend = band * d * origin.x * 0.20 * strength;
    half4 c = image.eval(p + v / r * bend);
    c.rgb += half3(.25,.52,.86) * half(band * strength * .45);
    return c;
}
"""

private class Shard(random: Random, index: Int) {
    val angle = index * 2.399963f + random.nextFloat() * .22f
    val axis = Offset(cos(angle), sin(angle))
    val speed = .18f + random.nextFloat() * 1.04f
    val spin = (random.nextFloat() - .5f) * 1000f
    val length = 3f + random.nextFloat() * 12f
    val tint = when (index % 4) { 0 -> Ice; 1 -> Signal; 2 -> Color(0xFF2774FF); else -> Color(0xFF527EF2) }
    val opacity = .38f + random.nextFloat() * .6f
    val path = Path().apply {
        moveTo(length, 0f); lineTo(-length * .56f, length * .33f); lineTo(-length, -length * .22f); close()
    }
}

@Composable
internal fun BadgeBurst(onExit: () -> Unit) {
    BackHandler(onBack = onExit)
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    val cycle = remember { BurstCycle() }
    val pieces = remember { val rng = Random(731); Array(184) { Shard(rng, it) } }
    val dots = remember { val rng = Random(951); Array(240) { Offset(rng.nextFloat(), rng.nextFloat()) } }
    var tick by remember { mutableLongStateOf(0L) }
    var total by remember { mutableIntStateOf(0) }
    val shader = remember { if (android.os.Build.VERSION.SDK_INT >= 33) android.graphics.RuntimeShader(WaveProgram) else null }
    LaunchedEffect(owner, cycle) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var pulseAt = 0L
            var lastPhase = BurstPhase.Ready
            try {
                while (true) withFrameMillis { now ->
                    cycle.update(now)
                    tick = now
                    if (cycle.phase == BurstPhase.Charging && now >= pulseAt) {
                        view.zeroHaptic(if (cycle.energy < .5f) ZeroHaptic.SelectionTick else ZeroHaptic.SoftImpact)
                        pulseAt = now + (230 - 195 * cycle.energy).toLong()
                    }
                    if (cycle.phase == BurstPhase.Burst && lastPhase != cycle.phase) {
                        view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                    }
                    if (lastPhase == BurstPhase.Rebuild && cycle.phase == BurstPhase.Ready) {
                        view.zeroHaptic(ZeroHaptic.Success)
                        total = cycle.count
                    }
                    lastPhase = cycle.phase
                }
            } finally { cycle.release(android.os.SystemClock.uptimeMillis()) }
        }
    }
    ZeroGlassHost(Modifier.fillMaxSize().background(Color(0xFF050B17)), sampledContent = {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val time = tick
            val age = cycle.elapsed
            val kick = if (time > 0 && age > 0f) exp(-9f * age) * 8.dp.toPx() else 0f
            translationX = kick * sin(age * 103f)
            translationY = kick * cos(age * 85f)
            if (android.os.Build.VERSION.SDK_INT >= 33 && shader != null && age > 0f && age < .68f) {
                shader.setFloatUniform("origin", size.width * .5f, size.height * .5f)
                shader.setFloatUniform("radius", size.maxDimension * age * 1.15f)
                shader.setFloatUniform("strength", (1f - age / .68f).coerceAtLeast(0f))
                renderEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "image").asComposeRenderEffect()
            } else renderEffect = null
        }.drawWithCache {
            val sky = Brush.radialGradient(listOf(Color(0xFF142F59), Color(0xFF091529), Color(0xFF050912)), androidx.compose.ui.geometry.Offset(size.width * .5f, size.height * .5f), size.maxDimension * .58f)
            val core = Brush.radialGradient(listOf(Ice, Color(0xFF3277FF), Color.Transparent), androidx.compose.ui.geometry.Offset(size.width * .5f, size.height * .5f), size.minDimension * .5f)
            val unit = size.minDimension / 360f
            val ring = Stroke(unit * 1.2f)
            onDrawBehind {
                val t = (tick % 60000L) / 1000f
                val q = cycle.energy
                val a = cycle.elapsed
                val returnT = ((a - 1.55f) / .78f).coerceIn(0f, 1f)
                val pull = returnT * returnT * (3f - 2f * returnT)
                drawRect(sky)
                dots.forEachIndexed { i, star ->
                    val ray = Offset(star.x * size.width, star.y * size.height) - center
                    val f = 1f - q * ((t * (.3f + (i % 8) * .055f) + i * .127f) % 1f)
                    val p = center + ray * f
                    drawLine(Ice.copy(alpha = .18f + i % 6 * .09f), p, p + ray * (.001f + q * q * .16f), unit * (.42f + i % 3 * .23f))
                }
                if (a == 0f || pull > 0f) {
                    val radius = (111f - q * 25f) * unit
                    val alpha = if (a == 0f) 1f else pull
                    drawCircle(Signal.copy(alpha = .17f * alpha), radius, style = ring)
                    rotate(t * 6f + q * q * 880f) {
                        repeat(120) { i ->
                            val theta = i * .05235988f
                            val u = Offset(cos(theta), sin(theta))
                            val length = if (i % 10 == 0) 11f else 4f
                            val color = if (i < q * 120f) Ice else Signal.copy(alpha = if (i % 10 == 0) .78f else .32f)
                            drawLine(color, center + u * (radius + 4f * unit), center + u * (radius + (4f + length) * unit), unit, alpha = alpha)
                        }
                    }
                    drawRect(core, alpha = q * q * .82f)
                }
                if (a > 0f) {
                    if (a < .075f) drawRect(core, alpha = (1f - a / .075f) * .92f)
                    repeat(2) { n ->
                        val radius = size.maxDimension * (a - n * .083f) * 1.15f
                        if (radius > 0f && a < .78f) drawCircle(if (n == 0) Ice else Signal, radius,
                            alpha = .8f * (1f - a / .78f), style = ring)
                    }
                    val distance = size.maxDimension * .63f * (1f - exp(-3.4f * a)) * (1f - pull)
                    pieces.forEachIndexed { i, piece ->
                        val ray = piece.axis
                        val p = center + ray * (distance * piece.speed + (1f - pull) * 18f * unit)
                        val opacity = piece.opacity * (1f - pull * pull)
                        val length = (exp(-5f * a) * 86f + 50f * sin(returnT * PI.toFloat())) * unit
                        drawLine(piece.tint, p, p + ray * (if (pull == 0f) -length else length), unit, alpha = opacity * .62f)
                        withTransform({
                            translate(p.x, p.y)
                            rotate(piece.spin * (a - pull), Offset.Zero)
                            scale(unit, unit * (.45f + .55f * abs(cos(a * (5 + i % 7)))), Offset.Zero)
                        }) { drawPath(piece.path, piece.tint, alpha = opacity) }
                    }
                }
            }
        })
    }, overlayContent = {
        Box(Modifier.align(Alignment.Center).size(150.dp).pointerInput(cycle) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if ((down.position - Offset(size.width * .5f, size.height * .5f)).getDistance() > 74.dp.toPx()) return@awaitEachGesture
                down.consume()
                cycle.press(down.uptimeMillis)
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                    }
                } finally { cycle.release(android.os.SystemClock.uptimeMillis()) }
            }
        }, contentAlignment = Alignment.Center) {
            ZeroGlassSurface(Modifier.size(132.dp).graphicsLayer {
                val q = cycle.energy
                val phase = (tick % 60000L).toFloat() * .001f
                val jitter = q * q * 4.4.dp.toPx()
                val a = cycle.elapsed
                val f = if (a == 0f) 1f else ((a - 2.03f) / .30f).coerceIn(0f, 1f)
                alpha = f
                translationX = jitter * sin(phase * 122f + q * q * 74f)
                translationY = jitter * cos(phase * 141f + q * q * 46f) + 2.dp.toPx() * sin(phase * 1.8f)
                scaleX = .55f + .45f * f + q * .15f + .08f * sin(PI.toFloat() * f)
                scaleY = scaleX
            }) {
                ZeroAgentMark(Modifier.size(98.dp).drawWithCache {
                    val glow = Brush.radialGradient(listOf(Ice, Color.Transparent), androidx.compose.ui.geometry.Offset(size.width * .5f, size.height * .5f), size.width * .65f)
                    onDrawWithContent { drawContent(); if (tick > 0) drawRect(glow, alpha = cycle.energy.pow(3) * .94f) }
                }, "ZeroFlow")
            }
        }
        Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp)) {
            ZeroGlassSurface(Modifier.size(76.dp, 44.dp), onClick = onExit) { Text("返回", color = Ice) }
        }
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("ZeroFlow  /  " + BuildConfig.VERSION_NAME + if (total > 0) "   × " + total else "", color = Signal, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            Text("長按徽章過載釋放", color = Ice, fontSize = 14.sp)
        }
    })
}
