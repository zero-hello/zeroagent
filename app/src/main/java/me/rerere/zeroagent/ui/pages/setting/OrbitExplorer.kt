package me.rerere.zeroagent.ui.pages.setting

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
internal fun OrbitLaunchMark(launchOrbit: () -> Unit) {
    val window = remember { OrbitTapWindow() }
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
            if (count == 6) launchOrbit()
        }, stringResource(R.string.accessibility_app_logo))
}

private val Ice = Color(0xFFDBE9FE)
private val Signal = Color(0xFF8BD8FF)

@Composable
internal fun OrbitExplorer(onExit: () -> Unit) {
    BackHandler(onBack = onExit)
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    val worlds = remember { orbitWorlds(Random.nextInt()) }
    val stars = remember { Random(733).let { rng -> List(152) { Offset(rng.nextFloat(), rng.nextFloat()) } } }
    var flight by remember { mutableStateOf(OrbitFlight()) }
    var held by remember { mutableStateOf(false) }
    var stick by remember { mutableStateOf(Offset.Zero) }
    var badge by remember { mutableStateOf(Offset.Zero) }
    var drift by remember { mutableStateOf(Offset.Zero) }
    var phase by remember { mutableFloatStateOf(0f) }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.MONOSPACE
        textAlign = android.graphics.Paint.Align.CENTER
        color = 0xFFDCE9FA.toInt()
    } }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = withFrameNanos { it }
            var pulse = 0f
            while (true) {
                withFrameNanos { now ->
                    val dt = ((now - last) * 1e-9f).coerceIn(0f, .05f)
                    last = now
                    val previous = flight
                    flight = previous.step(dt, held, stick.x, stick.y, worlds)
                    phase = (phase + dt * (.1f + 3.7f * flight.charge.pow(3))) % (2 * PI.toFloat())
                    if (!previous.flying && flight.flying || previous.visited != flight.visited) view.zeroHaptic(ZeroHaptic.Success)
                    if (held && !flight.flying) {
                        pulse -= dt
                        if (pulse <= 0f) {
                            view.zeroHaptic(if (flight.charge > .63f) ZeroHaptic.SoftImpact else ZeroHaptic.SelectionTick)
                            pulse = .32f - .24f * flight.charge
                        }
                    }
                    if (!held && !flight.flying && (badge != Offset.Zero || drift != Offset.Zero)) {
                        drift = (drift - badge * (dt * 100f)) * exp(-12f * dt)
                        badge += drift * dt
                        if (badge.getDistance() + drift.getDistance() < .08f) { badge = Offset.Zero; drift = Offset.Zero }
                    }
                }
            }
        }
    }
    ZeroGlassHost(modifier = Modifier.fillMaxSize().background(Color(0xFF060E1C)).pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val origin = down.position
            val flying = flight.flying
            val center = Offset(size.width / 2f, size.height / 2f)
            val grab = badge
            var dragged = false
            val canCharge = !flying && (origin - center - grab).getDistance() <= 76.dp.toPx()
            held = canCharge
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val delta = change.position - origin
                    if (flying) {
                        stick = delta / max(76.dp.toPx(), delta.getDistance())
                    } else if (canCharge && !flight.flying) {
                        if (delta.getDistance() > viewConfiguration.touchSlop) dragged = true
                        if (dragged) {
                            held = false
                            val radius = min(size.width, size.height) * .30f
                            val next = (grab + delta).let { it * min(1f, radius / max(1f, it.getDistance())) }
                            drift = (next - badge) * (1000f / (change.uptimeMillis - change.previousUptimeMillis).coerceAtLeast(12L))
                            badge = next
                        }
                    }
                    change.consume()
                }
            } finally { held = false; stick = Offset.Zero }
        }
    }, sampledContent = {
        Canvas(Modifier.fillMaxSize()) {
            val f = flight
            val c = center + if (f.flying) Offset.Zero else badge
            val scale = size.minDimension / 360f
            drawRect(Brush.radialGradient(listOf(Color(0xFF193669), Color(0xFF0B1932), Color(0xFF050B17)), c, size.maxDimension * .7f))
            stars.forEachIndexed { i, star ->
                val layer = (i % 5 + 1) * .11f
                val x = (star.x * size.width - f.x * scale * layer).mod(size.width)
                val y = (star.y * size.height - f.y * scale * layer).mod(size.height)
                val point = Offset(x, y)
                val streak = if (f.flying) Offset(f.vx, f.vy) * (.04f * layer * scale) else (point - c) * (f.charge.pow(4) * .45f)
                drawLine(Ice.copy(alpha = layer + .1f), point, point + streak + Offset(.75f, 0f), (.4f + layer) * scale)
            }
            if (!f.flying) {
                val radius = size.minDimension * .315f
                for (i in 0 until 96) {
                    val rad = i * PI.toFloat() / 48 + phase
                    val axis = Offset(cos(rad), sin(rad))
                    drawLine(if (i % 8 == 0) Ice else Signal.copy(.54f), c + axis * radius,
                        c + axis * (radius + if (i % 8 == 0) 9.dp.toPx() else 3.dp.toPx()), 1.dp.toPx())
                }
                val r = radius - 6.dp.toPx()
                drawCircle(Signal.copy(.22f), r, c, style = Stroke(1.dp.toPx()))
                drawArc(Signal, -90f, 360f * f.charge, false, c - Offset(r, r), androidx.compose.ui.geometry.Size(2*r, 2*r), style = Stroke(3.dp.toPx()))
                return@Canvas
            }
            worlds.forEachIndexed { i, planet ->
                val p = center + Offset(planet.x - f.x, planet.y - f.y) * scale
                val radius = planet.radius * scale
                val color = listOf(Signal, Color(0xFFB5ACFF), Color(0xFF82E3D4), Color(0xFFFFBE85), Ice)[i]
                val v = p - center
                if (v.getDistance() > size.minDimension * .42f) {
                    drawCircle(color, 2.dp.toPx(), center + v * (size.minDimension * .42f / v.getDistance()))
                }
                drawCircle(color.copy(.16f), radius, p)
                drawCircle(color, radius, p, style = Stroke(1.dp.toPx()))
                drawCircle(color.copy(.35f), radius * 1.22f, p, style = Stroke(.5.dp.toPx()))
                paint.textSize = 11.dp.toPx()
                val label = planet.name + if (planet.name in f.visited) " +" else ""
                val half = paint.measureText(label) / 2f
                val baseline = p.y + radius + 21.dp.toPx()
                if (p.x in half..(size.width - half) && baseline in 107.dp.toPx()..(size.height - 98.dp.toPx())) {
                    drawContext.canvas.nativeCanvas.drawText(label, p.x, baseline, paint)
                }
            }
            rotate(if (f.speed < .1f) 0f else atan2(f.vy, f.vx) * 180f / PI.toFloat() + 90f) {
                val r = 10.dp.toPx()
                val hull = Path().apply {
                    moveTo(center.x, center.y - 1.45f*r); lineTo(center.x + r, center.y + r)
                    lineTo(center.x, center.y + .52f*r); lineTo(center.x - r, center.y + r); this.close()
                }
                drawPath(hull, Ice)
                drawLine(Signal, center + Offset(0f, r), center + Offset(0f, r + stick.getDistance() * 24.dp.toPx()), 2.dp.toPx())
                paint.textSize = 9.dp.toPx(); paint.color = 0xFF193669.toInt()
                drawContext.canvas.nativeCanvas.drawText("Z", center.x, center.y + 3.dp.toPx(), paint)
                paint.color = 0xFFDCE9FA.toInt()
            }
        }
    }, overlayContent = {
        if (!flight.flying) {
            ZeroGlassSurface(Modifier.align(Alignment.Center).offset { androidx.compose.ui.unit.IntOffset(badge.x.roundToInt(), badge.y.roundToInt()) }.size(132.dp)) {
                ZeroAgentMark(Modifier.size(98.dp), "ZeroFlow")
            }
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                ZeroGlassSurface(Modifier.size(74.dp, 44.dp), onClick = onExit) { Text("返回", color = Ice) }
                Text("ZeroFlow  /  ${BuildConfig.VERSION_NAME}", color = Signal, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
            val info by remember { derivedStateOf {
                val f = flight
                if (!f.flying) "長按徽章蓄能  ·  ${(100*f.charge).toInt()}%"
                else "X ${f.x.roundToInt()}   Y ${f.y.roundToInt()}   V ${f.speed.roundToInt()}   ${f.visited.size}/${worlds.size}\n" +
                    (f.docked?.let { "已登陸 $it  ·  拖曳起飛" } ?: "拖曳推進  ·  放手自動靠近星體")
            } }
            Text(info, Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp), color = Ice, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        }
    })
}
